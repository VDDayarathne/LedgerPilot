package com.ledgerpilot.ledgerpilot_backend.documents.application;

import com.ledgerpilot.ledgerpilot_backend.common.domain.Money;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.documents.domain.*;
import com.ledgerpilot.ledgerpilot_backend.documents.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.TenantService;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service @Transactional(readOnly=true)
public class DocumentService {
    public static final int MAX_BYTES=10*1024*1024;
    private final DocumentRepository documents; private final JobRepository jobs; private final ResultRepository results;
    private final ReviewRepository reviews; private final DocumentStorage storage; private final TenantAccessService access;
    private final TenantService tenants; private final AuditService audit; private final ObjectMapper json;
    public DocumentService(DocumentRepository d,JobRepository j,ResultRepository r,ReviewRepository v,DocumentStorage s,TenantAccessService a,TenantService t,AuditService au,ObjectMapper mapper) {
        documents=d;jobs=j;results=r;reviews=v;storage=s;access=a;tenants=t;audit=au;json=mapper;
    }
    public record View(String id,String filename,String mediaType,long byteSize,String sha256,String status,String scanStatus,
                       boolean duplicate,boolean canReview,boolean canRetry,long version,Instant createdAt) {}
    public record JobView(String status,int attempts,String errorCode,Instant nextAttemptAt) {}
    public record ExtractionView(String id,int attempt,Instant createdAt,JsonNode result) {}
    public record ReviewView(String id,String reviewedBy,Instant createdAt,JsonNode snapshot) {}
    public record Detail(View document,JobView job,List<ExtractionView> extractions,List<ReviewView> reviews) {}
    public record Content(String filename,String mediaType,byte[] bytes) {}
    public record ReviewedSource(String documentId,String reviewId,String filename,String sha256,String merchant,
            LocalDate date,String currency,String subtotal,String tax,String total,String reference) {}

    public ReviewedSource reviewedSource(String id) {
        var c=access.context(Permission.DOCUMENT_READ);
        var d=visible(id,c,false);var reviewed=source(d);
        byte[] original;
        try{original=storage.read(d.getStorageKey());}catch(RuntimeException ex){throw error(409,"SOURCE_ORIGINAL_UNAVAILABLE","The original is unavailable. Restore its storage before using it for an expense.");}
        if(!hash(original).equals(d.getSha256()))throw error(409,"DOCUMENT_INTEGRITY_FAILED","The original failed its integrity check.");
        return reviewed;
    }

    public Page<ReviewedSource> reviewedSources(int page,int size) {
        var c=access.context(Permission.DOCUMENT_READ);
        if(page<0||size<1||size>100)throw error(422,"INVALID_PAGE","Use a page size between 1 and 100.");
        return documents.visible(c.tenantId(),c.actorId(),c.permissions().contains(Permission.DOCUMENT_READ_ALL),"REVIEWED",PageRequest.of(page,size)).map(this::source);
    }

    private ReviewedSource source(DocumentRecord d) {
        if(!"REVIEWED".equals(d.getStatus())||!"CLEAN".equals(d.getScanStatus()))
            throw error(409,"REVIEWED_SOURCE_REQUIRED","Confirm a safe document review before creating an expense.");
        var r=reviews.findAllByTenantIdAndDocumentIdOrderByCreatedAtDesc(d.getTenantId(),d.getId()).stream().findFirst().orElseThrow();
        var s=json.readTree(r.getSnapshotJson());
        return new ReviewedSource(d.getId(),r.getId(),d.getFilename(),d.getSha256(),s.path("merchant").asText(),
                LocalDate.parse(s.path("date").asText()),s.path("currency").asText(),s.path("subtotal").asText(),s.path("tax").asText(),s.path("total").asText(),s.path("reference").asText());
    }
    public record ReviewCommand(@NotBlank @Size(max=160) String merchant,@NotNull LocalDate date,
            @NotBlank @Pattern(regexp="[A-Z]{3}") String currency,
            @NotBlank @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?") String subtotal,
            @NotBlank @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?") String tax,
            @NotBlank @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?") String total,
            @Size(max=80) String reference,@NotBlank @Size(max=500) String reason,
            @NotNull Boolean duplicateAcknowledged,@NotNull @PositiveOrZero Long version) {}

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View upload(MultipartFile file,String uploadKey) {
        var c=tenants.lockForOperation(Permission.DOCUMENT_UPLOAD);
        try { UUID.fromString(uploadKey); } catch (Exception ex) { throw error(400,"UPLOAD_KEY_REQUIRED","Provide a UUID Idempotency-Key for this upload."); }
        String name=Objects.requireNonNullElse(file.getOriginalFilename(),"");
        if (name.isBlank() || name.length()>180 || name.contains("/") || name.contains("\\") || name.codePoints().anyMatch(Character::isISOControl))
            throw error(400,"INVALID_FILENAME","Use a plain filename of at most 180 characters.");
        if (file.isEmpty() || file.getSize()>MAX_BYTES) throw error(413,"DOCUMENT_SIZE_LIMIT","Upload a non-empty file no larger than 10 MB.");
        byte[] bytes;
        try (var input=file.getInputStream()) { bytes=input.readNBytes(MAX_BYTES+1); }
        catch (java.io.IOException ex) { throw error(400,"UPLOAD_UNREADABLE","The upload could not be read."); }
        if (bytes.length==0 || bytes.length>MAX_BYTES) throw error(413,"DOCUMENT_SIZE_LIMIT","Upload a non-empty file no larger than 10 MB.");
        String media=detect(bytes), suffix=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        boolean extension=switch(media) {case "image/png"->suffix.equals("png");case "image/jpeg"->Set.of("jpg","jpeg").contains(suffix);case "application/pdf"->suffix.equals("pdf");default->false;};
        if (!extension || !media.equals(file.getContentType())) throw error(415,"DOCUMENT_TYPE_MISMATCH","Upload a PNG, JPEG, or PDF with matching content and extension.");
        String hash=hash(bytes);
        var existing=documents.findByTenantIdAndUploaderIdAndUploadKey(c.tenantId(),c.actorId(),uploadKey);
        if (existing.isPresent()) {
            var d=existing.get();
            if (!hash.equals(d.getSha256()) || !name.equals(d.getFilename())) throw error(409,"UPLOAD_KEY_REUSED","This upload key was already used for another file.");
            return view(d,c);
        }
        var usage=documents.usage(c.tenantId());
        if (usage.getCount()>=1000 || usage.getBytes()+bytes.length>500L*1024*1024) throw error(413,"DOCUMENT_QUOTA","The local organization document limit has been reached.");
        String id=UUID.randomUUID().toString(),key=c.tenantId()+"/"+id+".bin";
        storage.write(key,bytes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) { if(status!=STATUS_COMMITTED) storage.removeUncommitted(key); }
        });
        var d=documents.saveAndFlush(new DocumentRecord(id,c.tenantId(),c.actorId(),name,media,bytes.length,hash,key,uploadKey));
        jobs.save(new ExtractionJob(c.tenantId(),d.getId(),c.actorId()));
        audit.record(c.tenantId(),c.actorId(),"DOCUMENT_UPLOADED","DOCUMENT",d.getId(),"media="+media+";bytes="+bytes.length);
        return view(d,c);
    }

    public Page<View> list(String status,int page,int size) {
        var c=access.context(Permission.DOCUMENT_READ);
        if (page<0||size<1||size>100) throw error(422,"INVALID_PAGE","Page must be non-negative and size between 1 and 100.");
        if (!status.isEmpty()&&!Set.of("QUEUED","PROCESSING","REVIEW_REQUIRED","REVIEWED","FAILED_RETRYABLE","FAILED_TERMINAL").contains(status)) throw error(400,"INVALID_DOCUMENT_STATUS","Unknown document status.");
        return documents.visible(c.tenantId(),c.actorId(),c.permissions().contains(Permission.DOCUMENT_READ_ALL),status,PageRequest.of(page,size)).map(d->view(d,c));
    }
    public Page<View> list(String status,String query,String sort,int page,int size) {
        var c=access.context(Permission.DOCUMENT_READ);
        if (page<0||size<1||size>100) throw error(422,"INVALID_PAGE","Page must be non-negative and size between 1 and 100.");
        if (!status.isEmpty()&&!Set.of("QUEUED","PROCESSING","REVIEW_REQUIRED","REVIEWED","FAILED_RETRYABLE","FAILED_TERMINAL").contains(status)) throw error(400,"INVALID_DOCUMENT_STATUS","Unknown document status.");
        if(query.length()>160)throw error(422,"SEARCH_TOO_LONG","Search supports at most 160 characters.");
        String term="%"+query.toLowerCase(java.util.Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";
        return documents.visibleSorted(c.tenantId(),c.actorId(),c.permissions().contains(Permission.DOCUMENT_READ_ALL),status,term,com.ledgerpilot.ledgerpilot_backend.common.api.ListSort.apply(PageRequest.of(page,size),sort,"createdAt,desc",java.util.Map.of("filename","filename","createdAt","createdAt","status","status"))).map(d->view(d,c));
    }
    public Detail detail(String id) {
        var c=access.context(Permission.DOCUMENT_READ); var d=visible(id,c,false);
        var j=jobs.findByTenantIdAndDocumentId(c.tenantId(),id).orElseThrow();
        return new Detail(view(d,c),new JobView(j.getStatus(),j.getAttempts(),j.getErrorCode(),j.getAvailableAt()),
                results.findAllByTenantIdAndDocumentIdOrderByAttemptDesc(c.tenantId(),id).stream().map(r->new ExtractionView(r.getId(),r.getAttempt(),r.getCreatedAt(),json.readTree(r.getResultJson()))).toList(),
                reviews.findAllByTenantIdAndDocumentIdOrderByCreatedAtDesc(c.tenantId(),id).stream().map(r->new ReviewView(r.getId(),r.getReviewedBy(),r.getCreatedAt(),json.readTree(r.getSnapshotJson()))).toList());
    }
    @Transactional
    public Content content(String id) {
        var c=access.context(Permission.DOCUMENT_READ); var d=visible(id,c,false);
        if (!"CLEAN".equals(d.getScanStatus())) throw error(409,"DOCUMENT_QUARANTINED","The original is unavailable until safety checks pass.");
        var bytes=storage.read(d.getStorageKey());
        if (!hash(bytes).equals(d.getSha256())) throw error(409,"DOCUMENT_INTEGRITY_FAILED","The original failed its integrity check.");
        audit.record(c.tenantId(),c.actorId(),"DOCUMENT_DOWNLOADED","DOCUMENT",id,null);
        return new Content(d.getFilename(),d.getMediaType(),bytes);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View retry(String id,long version) {
        var c=access.context(Permission.DOCUMENT_UPLOAD);
        var j=jobs.lockByTenantAndDocument(c.tenantId(),id).orElseThrow(()->notFound());
        var d=visible(id,c,true);
        checkVersion(d,version);
        if (!Set.of("FAILED_RETRYABLE","FAILED_TERMINAL").contains(d.getStatus()) || "REJECTED".equals(d.getScanStatus()))
            throw error(409,"DOCUMENT_RETRY_DENIED","This document cannot be retried in its current state.");
        if (j.getAttempts()>=6) throw error(409,"DOCUMENT_RETRY_LIMIT","The document reached its retry limit. Upload a corrected file.");
        j.setStatus("QUEUED");j.setRequestedBy(c.actorId());j.setErrorCode(null);j.setAvailableAt(Instant.now());j.setLeaseToken(null);j.setLeaseUntil(null);
        d.setStatus("QUEUED");documents.flush();
        audit.record(c.tenantId(),c.actorId(),"DOCUMENT_RETRY_REQUESTED","DOCUMENT",id,null);return view(d,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View reextract(String id,long version) {
        var c=access.context(Permission.DOCUMENT_UPLOAD);
        var j=jobs.lockByTenantAndDocument(c.tenantId(),id).orElseThrow(()->notFound());
        var d=visible(id,c,true);
        checkVersion(d,version);
        if (!Set.of("REVIEW_REQUIRED").contains(d.getStatus()) || !"CLEAN".equals(d.getScanStatus()))
            throw error(409,"DOCUMENT_REEXTRACTION_DENIED","Only an unreviewed document ready for review can be extracted again.");
        if (j.getAttempts()>=6) throw error(409,"DOCUMENT_RETRY_LIMIT","The document reached its retry limit. Upload a corrected file.");
        j.setStatus("QUEUED");j.setRequestedBy(c.actorId());j.setErrorCode(null);j.setAvailableAt(Instant.now());j.setLeaseToken(null);j.setLeaseUntil(null);
        d.setStatus("QUEUED");documents.flush();
        audit.record(c.tenantId(),c.actorId(),"DOCUMENT_REEXTRACTION_REQUESTED","DOCUMENT",id,null);return view(d,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View review(String id,ReviewCommand r) {
        var c=access.context(Permission.DOCUMENT_REVIEW);
        var j=jobs.lockByTenantAndDocument(c.tenantId(),id).orElseThrow(()->notFound());
        var d=visible(id,c,true);checkVersion(d,r.version());
        if (!c.permissions().contains(Permission.DOCUMENT_REVIEW_ALL)&&!d.getUploaderId().equals(c.actorId())) throw notFound();
        if (!"CLEAN".equals(d.getScanStatus()) || !Set.of("REVIEW_REQUIRED","FAILED_RETRYABLE","FAILED_TERMINAL").contains(d.getStatus()))
            throw error(409,"DOCUMENT_REVIEW_DENIED","Wait for safety checks and active processing to finish before reviewing.");
        if (d.getStatus().equals("REVIEWED")) throw error(409,"DOCUMENT_ALREADY_REVIEWED","This review is already finalized.");
        boolean duplicate=documents.existsByTenantIdAndSha256AndIdNot(c.tenantId(),d.getSha256(),id);
        if (duplicate&&!r.duplicateAcknowledged()) throw error(422,"DUPLICATE_ACKNOWLEDGEMENT_REQUIRED","Acknowledge the duplicate warning before confirming.");
        if (r.date().isAfter(LocalDate.now(java.time.ZoneOffset.UTC).plusDays(1))) throw error(422,"DOCUMENT_DATE_INVALID","The document date cannot be in the future.");
        try {
            Money subtotal=new Money(new BigDecimal(r.subtotal()),r.currency()),tax=new Money(new BigDecimal(r.tax()),r.currency()),total=new Money(new BigDecimal(r.total()),r.currency());
            if (subtotal.amount().signum()<0||tax.amount().signum()<0||total.amount().signum()<=0||subtotal.add(tax).amount().compareTo(total.amount())!=0)
                throw error(422,"DOCUMENT_TOTAL_MISMATCH","Subtotal plus tax must exactly equal a positive total.");
        } catch (IllegalArgumentException|ArithmeticException ex) { throw error(422,"DOCUMENT_MONEY_INVALID","Use a supported currency and its exact decimal precision."); }
        var extraction=results.findFirstByTenantIdAndDocumentIdOrderByAttemptDesc(c.tenantId(),id).orElse(null);
        reviews.save(new DocumentReview(c.tenantId(),id,c.actorId(),extraction==null?null:extraction.getId(),json.writeValueAsString(r)));
        d.setStatus("REVIEWED");j.setStatus("COMPLETED");j.setLeaseToken(null);j.setLeaseUntil(null);documents.flush();
        audit.record(c.tenantId(),c.actorId(),"DOCUMENT_REVIEWED","DOCUMENT",id,"source="+(extraction==null?"MANUAL":"EXTRACTION")+";duplicateAcknowledged="+r.duplicateAcknowledged());
        return view(d,c);
    }
    private DocumentRecord visible(String id,TenantAccessService.Context c,boolean lock) {
        var d=(lock?documents.lock(c.tenantId(),id):documents.findByTenantIdAndId(c.tenantId(),id)).orElseThrow(()->notFound());
        if (!c.permissions().contains(Permission.DOCUMENT_READ_ALL)&&!d.getUploaderId().equals(c.actorId())) throw notFound();
        return d;
    }
    private View view(DocumentRecord d,TenantAccessService.Context c) {
        boolean own=d.getUploaderId().equals(c.actorId());
        return new View(d.getId(),d.getFilename(),d.getMediaType(),d.getByteSize(),d.getSha256(),d.getStatus(),d.getScanStatus(),
                documents.existsByTenantIdAndSha256AndIdNot(c.tenantId(),d.getSha256(),d.getId()),
                c.permissions().contains(Permission.DOCUMENT_REVIEW)&&(own||c.permissions().contains(Permission.DOCUMENT_REVIEW_ALL)),
                c.permissions().contains(Permission.DOCUMENT_UPLOAD)&&(own||c.permissions().contains(Permission.DOCUMENT_REVIEW_ALL)),d.getVersion(),d.getCreatedAt());
    }
    private void checkVersion(DocumentRecord d,long version) { if(d.getVersion()!=version)throw error(409,"STALE_VERSION","The document changed. Reload it before continuing."); }
    private ApiException notFound() { return error(404,"DOCUMENT_NOT_FOUND","Document not found."); }
    private ApiException error(int status,String code,String message) { return new ApiException(HttpStatus.valueOf(status),code,message); }
    public static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch(java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    private String detect(byte[] b) {
        if(b.length>=8&&Arrays.equals(Arrays.copyOf(b,8),new byte[]{(byte)137,80,78,71,13,10,26,10}))return "image/png";
        if(b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255)return "image/jpeg";
        if(b.length>=5&&new String(b,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-"))return "application/pdf";
        throw error(415,"DOCUMENT_TYPE_UNSUPPORTED","Only PNG, JPEG, and PDF content is supported.");
    }
}

