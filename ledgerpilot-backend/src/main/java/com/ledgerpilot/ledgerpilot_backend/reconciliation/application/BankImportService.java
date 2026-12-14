package com.ledgerpilot.ledgerpilot_backend.reconciliation.application;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.*;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence.*;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static com.ledgerpilot.ledgerpilot_backend.reconciliation.application.BankContracts.*;
import static com.ledgerpilot.ledgerpilot_backend.reconciliation.application.BankService.*;
@Service @Transactional(readOnly=true)
public class BankImportService {
    private final BankService banks;private final BankImportRepository imports;private final BankTransactionRepository transactions;private final BankCsv parser;private final BankCsvCipher cipher;private final TenantAccessService access;private final AuditService audit;private final ObjectMapper json;
    public BankImportService(BankService b,BankImportRepository i,BankTransactionRepository t,BankCsv p,BankCsvCipher c,TenantAccessService a,AuditService au,ObjectMapper j){banks=b;imports=i;transactions=t;parser=p;cipher=c;access=a;audit=au;json=j;}
    public Page<ImportView> list(String bank,int p,int size){var a=banks.read(bank);return imports.findAllByTenantIdAndBankAccountIdOrderByCreatedAtDesc(a.getTenantId(),bank,page(p,size)).map(this::view);}
    public Page<ImportView> list(String bank,int p,int size,String sort){var a=banks.read(bank);return imports.findAllByTenantIdAndBankAccountId(a.getTenantId(),bank,com.ledgerpilot.ledgerpilot_backend.common.api.ListSort.apply(page(p,size),sort,"createdAt,desc",java.util.Map.of("filename","filename","createdAt","createdAt","status","status"))).map(this::view);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ImportDetail preview(String bank,MultipartFile file){
        var locked=banks.lock(bank,Permission.BANK_MANAGE);var a=locked.account();banks.active(a);String name=file.getOriginalFilename();
        if(name==null||name.isBlank()||name.length()>160||name.contains("..")||name.contains("/")||name.contains("\\")||name.chars().anyMatch(c->c<32)||!name.toLowerCase(Locale.ROOT).endsWith(".csv"))throw error(422,"CSV_FILENAME_INVALID","Use a plain .csv filename without a path.");
        if(file.getSize()==0||file.getSize()>BankCsv.MAX_BYTES)throw error(413,"CSV_SIZE_INVALID","Use a nonempty CSV up to 1 MiB.");String media=file.getContentType();if(media!=null)media=media.split(";",2)[0].strip();if(media!=null&&!Set.of("text/csv","text/plain","application/vnd.ms-excel","application/octet-stream").contains(media.toLowerCase(Locale.ROOT)))throw error(415,"CSV_MEDIA_INVALID","Upload a UTF-8 CSV file.");
        byte[] raw;try{raw=file.getBytes();}catch(java.io.IOException e){throw error(422,"CSV_READ_FAILED","The CSV could not be read.");}String hash=BankCsv.hash(raw);var existing=imports.findByTenantIdAndBankAccountIdAndSha256(a.getTenantId(),bank,hash);if(existing.isPresent())return detail(existing.get(),a);
        var rows=parser.parse(raw,a.getCurrency());var i=new BankImport();i.setTenantId(a.getTenantId());i.setBankAccountId(bank);i.setFilename(name);i.setSha256(hash);i.setEncryptedSource(cipher.encrypt(raw,context(i)));i.setNormalizedJson(json.writeValueAsString(rows));i.setRowCount(rows.size());i.setCreatedBy(locked.context().actorId());i=imports.saveAndFlush(i);audit.record(a.getTenantId(),locked.context().actorId(),"BANK_IMPORT_PREVIEWED","BANK_IMPORT",i.getId(),"rows="+rows.size());return detail(i,a);
    }
    @Transactional public ImportDetail detail(String bank,String id){var a=banks.read(bank);var i=find(a,id);var c=access.context(Permission.BANK_READ);audit.record(c.tenantId(),c.actorId(),"BANK_IMPORT_VIEWED","BANK_IMPORT",id,"status="+i.getStatus());return detail(i,a);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ImportDetail commit(String bank,String id,Commit request){
        var locked=banks.lock(bank,Permission.BANK_MANAGE);var a=locked.account();var i=find(a,id);String commandHash=hash(new Commit(request.version(),request.bankVersion(),request.previewHash(),request.acknowledgedRows().stream().sorted().toList(),request.reason()));
        if(i.getStatus().equals("COMMITTED")){if(commandHash.equals(i.getCommitRequestHash()))return detail(i,a);throw error(409,"BANK_IMPORT_ALREADY_COMMITTED","This import was committed with a different command. Read the saved outcome.");}
        banks.active(a);version(i.getVersion(),request.version());version(a.getVersion(),request.bankVersion());var rows=classify(i);if(!hash(rows).equals(request.previewHash()))throw error(409,"IMPORT_PREVIEW_STALE","Duplicate classifications changed. Reload the preview and review it again.");
        if(rows.stream().anyMatch(r->r.status().equals("CONFLICT")))throw error(409,"BANK_TRANSACTION_ID_CONFLICT","An existing transaction ID has different data. Correct the source; nothing was imported.");
        var required=rows.stream().filter(r->r.status().equals("POSSIBLE_DUPLICATE")).map(r->r.source().row()).collect(java.util.stream.Collectors.toSet());var ack=new HashSet<>(request.acknowledgedRows());if(ack.size()!=request.acknowledgedRows().size()||!ack.equals(required))throw error(422,"DUPLICATE_ACKNOWLEDGEMENT_REQUIRED","Explicitly acknowledge exactly the possible-duplicate rows before committing.");
        var known=new HashMap<String,BankTransaction>();var sources=sourceRows(i);transactions.findAllByTenantIdAndBankAccountIdAndExternalKeyIn(a.getTenantId(),bank,sources.stream().map(SourceRow::externalKey).toList()).forEach(t->known.put(t.getExternalKey(),t));
        List<PreviewRow> outcomes=new ArrayList<>();int inserted=0,duplicates=0;for(var row:rows){var r=row.source();BankTransaction t;
            if(row.status().equals("EXACT_DUPLICATE")){t=known.get(r.externalKey());duplicates++;}
            else{t=new BankTransaction();t.setTenantId(a.getTenantId());t.setBankAccountId(bank);t.setImportId(id);t.setSourceRow(r.row());t.setExternalId(r.transactionId());t.setExternalKey(r.externalKey());t.setFingerprint(r.fingerprint());t.setValueDate(r.date());t.setDescription(r.description());t.setReference(r.reference());t.setCurrency(r.currency());t.setAmount(new BigDecimal(r.amount()));t=transactions.saveAndFlush(t);known.put(r.externalKey(),t);inserted++;}
            outcomes.add(new PreviewRow(r,row.status().equals("EXACT_DUPLICATE")?"SKIPPED_DUPLICATE":row.status().equals("POSSIBLE_DUPLICATE")?"IMPORTED_ACKNOWLEDGED_DUPLICATE":"IMPORTED",row.existingTransactionId(),row.explanation(),t.getId()));
        }
        i.setStatus("COMMITTED");i.setCommittedBy(locked.context().actorId());i.setCommittedAt(Instant.now());i.setCommitRequestHash(commandHash);i.setOutcomesJson(json.writeValueAsString(outcomes));i.setCommitReason(request.reason());i.setInsertedCount(inserted);i.setDuplicateCount(duplicates);imports.flush();banks.changed(a);audit.record(a.getTenantId(),locked.context().actorId(),"BANK_IMPORT_COMMITTED","BANK_IMPORT",id,"inserted="+inserted+";duplicates="+duplicates+";acknowledged="+ack.size());return detail(i,a);
    }
    public record Original(String filename,byte[] bytes){}
    @Transactional public Original original(String bank,String id){var a=banks.read(bank);var i=find(a,id);byte[] bytes;try{bytes=cipher.decrypt(i.getEncryptedSource(),context(i));if(!BankCsv.hash(bytes).equals(i.getSha256()))throw new IllegalStateException();}catch(RuntimeException e){throw error(409,"STATEMENT_INTEGRITY_FAILED","The preserved statement could not pass its integrity check.");}var c=access.context(Permission.BANK_READ);audit.record(a.getTenantId(),c.actorId(),"BANK_IMPORT_DOWNLOADED","BANK_IMPORT",id,"sha256="+i.getSha256());return new Original(i.getFilename(),bytes);}
    private ImportDetail detail(BankImport i,BankAccount a){boolean committed=i.getStatus().equals("COMMITTED");List<PreviewRow> rows=committed?json.readValue(i.getOutcomesJson(),new TypeReference<List<PreviewRow>>(){}):classify(i);return new ImportDetail(view(i),banks.view(a),hash(rows),rows,count(rows,"NEW"),count(rows,"EXACT_DUPLICATE"),count(rows,"POSSIBLE_DUPLICATE"),count(rows,"CONFLICT"),i.getCommitReason());}
    private List<PreviewRow> classify(BankImport i){
        var source=sourceRows(i);var byKey=new HashMap<String,BankTransaction>();transactions.findAllByTenantIdAndBankAccountIdAndExternalKeyIn(i.getTenantId(),i.getBankAccountId(),source.stream().map(SourceRow::externalKey).toList()).forEach(t->byKey.put(t.getExternalKey(),t));
        var byFingerprint=new HashMap<String,BankTransaction>();transactions.findAllByTenantIdAndBankAccountIdAndFingerprintIn(i.getTenantId(),i.getBankAccountId(),source.stream().map(SourceRow::fingerprint).toList()).stream().sorted(Comparator.comparing(BankTransaction::getId)).forEach(t->byFingerprint.putIfAbsent(t.getFingerprint(),t));
        var seenKeys=new HashMap<String,SourceRow>();var seenFingerprints=new HashMap<String,SourceRow>();List<PreviewRow> rows=new ArrayList<>();for(var r:source){var exact=byKey.get(r.externalKey());var prior=seenKeys.get(r.externalKey());String status="NEW",existingId=null,explanation="New transaction ID and payload.";
            if(exact!=null){existingId=exact.getId();status=exact.getFingerprint().equals(r.fingerprint())?"EXACT_DUPLICATE":"CONFLICT";explanation=status.equals("CONFLICT")?"This transaction ID already exists with different source data.":"This transaction ID and normalized source data were already imported.";}
            else if(prior!=null){status=prior.fingerprint().equals(r.fingerprint())?"EXACT_DUPLICATE":"CONFLICT";explanation="This transaction ID also appears in record "+prior.row()+" of this file.";}
            else if(byFingerprint.containsKey(r.fingerprint())){status="POSSIBLE_DUPLICATE";existingId=byFingerprint.get(r.fingerprint()).getId();explanation="Identical date, description, reference, amount and currency have a different imported ID. Verify this is a distinct bank movement.";}
            else if(seenFingerprints.containsKey(r.fingerprint())){status="POSSIBLE_DUPLICATE";explanation="Identical payload appears under another ID in record "+seenFingerprints.get(r.fingerprint()).row()+". Verify this is a distinct movement.";}
            rows.add(new PreviewRow(r,status,existingId,explanation,null));seenKeys.putIfAbsent(r.externalKey(),r);seenFingerprints.putIfAbsent(r.fingerprint(),r);
        }return rows;
    }
    private BankImport find(BankAccount a,String id){return imports.findByTenantIdAndBankAccountIdAndId(a.getTenantId(),a.getId(),id).orElseThrow(BankService::notFound);}
    private List<SourceRow> sourceRows(BankImport i){return json.readValue(i.getNormalizedJson(),new TypeReference<List<SourceRow>>(){});}
    private String hash(Object value){return BankCsv.hash(json.writeValueAsString(value).getBytes(StandardCharsets.UTF_8));}
    private static String context(BankImport i){return i.getTenantId()+":"+i.getBankAccountId()+":"+i.getSha256();}
    private static int count(List<PreviewRow> rows,String status){return (int)rows.stream().filter(r->r.status().equals(status)).count();}
    private ImportView view(BankImport i){return new ImportView(i.getId(),i.getFilename(),i.getSha256(),i.getStatus(),i.getRowCount(),i.getInsertedCount(),i.getDuplicateCount(),i.getCommittedBy(),i.getCommittedAt(),i.getVersion(),i.getCreatedAt());}
}
