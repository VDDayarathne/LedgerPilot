package com.ledgerpilot.ledgerpilot_backend.postings.application;

import com.ledgerpilot.ledgerpilot_backend.accounting.application.LedgerService;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.common.domain.Money;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseService;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseContracts.Snapshot;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.*;
import com.ledgerpilot.ledgerpilot_backend.postings.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static com.ledgerpilot.ledgerpilot_backend.postings.application.JournalContracts.*;

@Service @Transactional(readOnly=true)
public class JournalService {
    private final JournalRepository journals;private final JournalLineRepository lines;private final JournalEventRepository events;private final JournalSequenceRepository sequences;private final JournalOutboxRepository outbox;
    private final ExpenseService expenses;private final LedgerService ledger;private final TenantService tenants;private final TenantAccessService access;private final ApproverDirectory people;private final AuditService audit;private final ObjectMapper json;
    public JournalService(JournalRepository j,JournalLineRepository l,JournalEventRepository e,JournalSequenceRepository s,JournalOutboxRepository o,ExpenseService exp,LedgerService led,TenantService t,TenantAccessService a,ApproverDirectory p,AuditService au,ObjectMapper mapper){journals=j;lines=l;events=e;sequences=s;outbox=o;expenses=exp;ledger=led;tenants=t;access=a;people=p;audit=au;json=mapper;}
    public Configuration configuration(){var c=access.context(Permission.JOURNAL_READ);return new Configuration(c.baseCurrency(),c.permissions().contains(Permission.JOURNAL_MANAGE),c.permissions().contains(Permission.JOURNAL_POST));}
    public record PostedBankLine(String id,String journalId,String number,LocalDate date,String kind,String currency,String accountId,String description,String amount){}
    public Page<PostedBankLine> bankLines(String account,LocalDate from,LocalDate to,int p,int size){var c=access.context(Permission.BANK_READ);range(from,to);return lines.bankLines(c.tenantId(),account,from,to,page(p,size)).map(this::bankLineView);}
    public PostedBankLine bankLine(String account,String id){var c=access.context(Permission.BANK_READ);return lines.bankLine(c.tenantId(),account,id).map(this::bankLineView).orElseThrow(()->error(404,"POSTED_BANK_LINE_NOT_FOUND","No posted journal line matches this bank ledger account."));}
    private PostedBankLine bankLineView(JournalLineRepository.BankLine l){return new PostedBankLine(l.getId(),l.getJournalId(),l.getNumber(),l.getAccountingDate(),l.getKind(),l.getCurrency(),l.getAccountId(),l.getDescription(),money(l.getDebit().subtract(l.getCredit()),l.getCurrency()));}
    public Page<com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseContracts.ExpenseView> sources(int page,int size){return expenses.approvedForPosting(page,size);}
    public ExpenseService.ApprovedSource source(String id){return expenses.approvedSource(id);}
    public Page<View> list(String state,String expense,LocalDate from,LocalDate to,int page,int size){var c=access.context(Permission.JOURNAL_READ);range(from,to);if(!Set.of("","DRAFT","READY_FOR_REVIEW","POSTED","REJECTED").contains(state))throw error(422,"JOURNAL_STATUS_INVALID","Unknown journal status.");return journals.search(c.tenantId(),state,expense,from,to,page(page,size)).map(j->view(j,c));}
    @Transactional public Detail detail(String id){var c=access.context(Permission.JOURNAL_READ);var j=find(c,id,false);audit.record(c.tenantId(),c.actorId(),"JOURNAL_VIEWED","JOURNAL",id,"status="+j.getStatus());return new Detail(view(j,c),json.readTree(j.getSourceJson()),events.findAllByTenantIdAndJournalIdOrderByCreatedAtDesc(c.tenantId(),id).stream().map(e->new History(e.getId(),e.getActorName(),e.getAction(),e.getComment(),e.getCreatedAt(),json.readTree(e.getSnapshotJson()))).toList());}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View create(Create request){
        var c=tenants.lockForOperation(Permission.JOURNAL_MANAGE);var source=expenses.approvedSource(request.expenseId());var s=source.snapshot();currency(s,c);
        var previous=journals.findFirstByTenantIdAndExpenseIdAndKindOrderByGenerationDesc(c.tenantId(),request.expenseId(),"EXPENSE");int generation=1;String replaces=null;
        if(previous.isPresent()){
            var p=previous.get();if(!"POSTED".equals(p.getStatus())){if(Objects.equals(blank(request.replacesId()),p.getReplacesId())&&sameDraft(p,request.draft())&&p.getPreparedBy().equals(c.actorId()))return view(p,c);throw error(409,"JOURNAL_SOURCE_EXISTS","This expense already has a journal draft. Open and edit it instead.");}
            var reversal=journals.findByTenantIdAndReversesId(c.tenantId(),p.getId());
            if(blank(request.replacesId())==null){if(sameDraft(p,request.draft())&&p.getPreparedBy().equals(c.actorId()))return view(p,c);throw error(409,"REPLACEMENT_INTENT_REQUIRED","Open the existing journal or explicitly name the reversed journal being replaced.");}
            if(!p.getId().equals(request.replacesId()))throw error(409,"JOURNAL_GENERATION_STALE","Replace only the latest posted expense journal.");
            if(reversal.isEmpty()||!"POSTED".equals(reversal.get().getStatus()))throw error(409,"EXPENSE_ALREADY_POSTED","Post a full reversal before preparing a replacement journal.");
            generation=p.getGeneration()+1;replaces=p.getId();
        }
        else if(blank(request.replacesId())!=null)throw error(409,"REPLACEMENT_SOURCE_INVALID","No prior expense journal exists to replace.");
        var j=new Journal();j.setTenantId(c.tenantId());j.setExpenseId(s.expenseId());j.setApprovedRunId(source.runId());j.setSubmitterId(s.submitterId());j.setGeneration(generation);j.setReplacesId(replaces);j.setSourceJson(json.writeValueAsString(s));j.setCurrency(s.currency());j.setDescription(s.description());j.setPreparedBy(c.actorId());setDraft(j,request.draft());var generated=generate(j,s);j=journals.saveAndFlush(j);replaceLines(j,generated);record(j,c,"CREATED",request.draft().reason());return view(j,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View edit(String id,Edit request){var c=tenants.lockForOperation(Permission.JOURNAL_MANAGE);var j=find(c,id,true);version(j,request.version());if(!Set.of("DRAFT","REJECTED").contains(j.getStatus())||!j.getKind().equals("EXPENSE"))throw error(409,"JOURNAL_EDIT_DENIED","Only an expense draft or rejected journal can be edited. Reopen review first.");var source=checkSource(j,c);setDraft(j,request.draft());replaceLines(j,generate(j,source));j.setStatus("DRAFT");j.setActivitySequence(j.getActivitySequence()+1);journals.flush();record(j,c,"DRAFT_UPDATED",request.draft().reason());return view(j,c);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View review(String id,Action request){return transition(id,request,"READY_FOR_REVIEW");}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View reject(String id,Action request){return transition(id,request,"REJECTED");}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View reopen(String id,Action request){return transition(id,request,"DRAFT");}
    private View transition(String id,Action request,String target){
        var c=tenants.lockForOperation(Permission.JOURNAL_MANAGE);var j=find(c,id,true);if(replay(j,c,request,target))return view(j,c);version(j,request.version());
        boolean allowed=target.equals("READY_FOR_REVIEW")?j.getStatus().equals("DRAFT"):target.equals("DRAFT")?Set.of("READY_FOR_REVIEW","REJECTED").contains(j.getStatus()):Set.of("DRAFT","READY_FOR_REVIEW").contains(j.getStatus());
        if(!allowed)throw error(409,"JOURNAL_TRANSITION_DENIED","This journal cannot make the requested transition.");
        if(target.equals("READY_FOR_REVIEW"))validate(j,c);j.setStatus(target);j.setActivitySequence(j.getActivitySequence()+1);journals.flush();record(j,c,target,request.comment());return view(j,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View post(String id,Action request){
        var c=tenants.lockForOperation(Permission.JOURNAL_POST);var j=find(c,id,true);
        if(j.getSubmitterId().equals(c.actorId()))throw error(403,"SELF_POSTING_DENIED","The expense submitter cannot post their own expense or its reversal.");
        if(replay(j,c,request,"POSTED"))return view(j,c);version(j,request.version());if(!"READY_FOR_REVIEW".equals(j.getStatus()))throw error(409,"JOURNAL_NOT_READY","Request accountant review before posting.");
        validate(j,c);
        if(j.getKind().equals("EXPENSE")){
            var latest=journals.findFirstByTenantIdAndExpenseIdAndKindOrderByGenerationDesc(c.tenantId(),j.getExpenseId(),"EXPENSE").orElseThrow();if(!latest.getId().equals(id))throw error(409,"JOURNAL_GENERATION_STALE","A later generation exists.");
            if(j.getReplacesId()!=null&&!journals.findByTenantIdAndReversesId(c.tenantId(),j.getReplacesId()).filter(r->r.getStatus().equals("POSTED")).isPresent())throw error(409,"REVERSAL_NOT_POSTED","The replaced journal must be fully reversed first.");
        }
        var sequence=sequences.findByTenantId(c.tenantId()).orElseGet(()->{var s=new JournalSequence();s.setTenantId(c.tenantId());return sequences.saveAndFlush(s);});sequence.setLastNumber(Math.addExact(sequence.getLastNumber(),1));j.setNumber("JN-"+String.format(Locale.ROOT,"%06d",sequence.getLastNumber()));j.setStatus("POSTED");j.setPostedBy(c.actorId());j.setPostedAt(Instant.now());j.setActivitySequence(j.getActivitySequence()+1);journals.flush();record(j,c,"POSTED",request.comment());var event=new JournalOutbox();event.setTenantId(c.tenantId());event.setJournalId(id);event.setPayloadJson(json.writeValueAsString(view(j,c)));outbox.save(event);return view(j,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View reversal(String id,Reversal request){
        var c=tenants.lockForOperation(Permission.JOURNAL_MANAGE);var original=find(c,id,true);if(!original.getStatus().equals("POSTED")||!original.getKind().equals("EXPENSE"))throw error(409,"REVERSAL_SOURCE_INVALID","Only a posted expense journal can be fully reversed.");
        var existing=journals.findByTenantIdAndReversesId(c.tenantId(),id);if(existing.isPresent()){var r=existing.get();if(r.getAccountingDate().equals(request.accountingDate())&&r.getReason().equals(request.reason())&&r.getPreparedBy().equals(c.actorId()))return view(r,c);throw error(409,"REVERSAL_EXISTS","A reversal already exists. Open its draft instead.");}
        version(original,request.version());ledger.requireOpenPeriod(request.accountingDate());var j=new Journal();j.setTenantId(c.tenantId());j.setExpenseId(original.getExpenseId());j.setApprovedRunId(original.getApprovedRunId());j.setSubmitterId(original.getSubmitterId());j.setGeneration(original.getGeneration());j.setKind("REVERSAL");j.setReversesId(id);j.setSourceJson(original.getSourceJson());j.setCurrency(original.getCurrency());j.setAccountingDate(request.accountingDate());j.setDescription(original.getDescription());j.setReason(request.reason());j.setTaxTreatment(original.getTaxTreatment());j.setTaxCodeId(original.getTaxCodeId());j.setOffsetAccountId(original.getOffsetAccountId());j.setMappingJson(original.getMappingJson());j.setPreparedBy(c.actorId());var swapped=swapped(original);j=journals.saveAndFlush(j);replaceLines(j,swapped);record(j,c,"REVERSAL_CREATED",request.reason());return view(j,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View editReversal(String id,Reversal request){var c=tenants.lockForOperation(Permission.JOURNAL_MANAGE);var j=find(c,id,true);version(j,request.version());if(!j.getKind().equals("REVERSAL")||!Set.of("DRAFT","REJECTED").contains(j.getStatus()))throw error(409,"REVERSAL_EDIT_DENIED","Only a draft/rejected reversal date and reason may change.");ledger.requireOpenPeriod(request.accountingDate());j.setAccountingDate(request.accountingDate());j.setReason(request.reason());j.setStatus("DRAFT");j.setActivitySequence(j.getActivitySequence()+1);journals.flush();record(j,c,"REVERSAL_UPDATED",request.reason());return view(j,c);}
    private void setDraft(Journal j,Draft d){if(d.taxTreatment()==TaxTreatment.EXPENSE&&blank(d.taxCodeId())!=null)throw error(422,"TAX_TREATMENT_INVALID","Expensed tax cannot also use an input-tax code.");j.setAccountingDate(d.accountingDate());j.setOffsetAccountId(d.offsetAccountId());j.setTaxTreatment(d.taxTreatment().name());j.setTaxCodeId(blank(d.taxCodeId()));j.setMappingJson(json.writeValueAsString(d.lineAccountIds()));j.setReason(d.reason());}
    private Snapshot checkSource(Journal j,TenantAccessService.Context c){var source=expenses.approvedSource(j.getExpenseId());currency(source.snapshot(),c);if(!source.runId().equals(j.getApprovedRunId())||!json.writeValueAsString(source.snapshot()).equals(j.getSourceJson()))throw error(409,"APPROVED_SOURCE_CHANGED","The approved source no longer matches the journal snapshot.");return source.snapshot();}
    private void currency(Snapshot s,TenantAccessService.Context c){if(!s.currency().equals(c.baseCurrency()))throw error(422,"FX_NOT_SUPPORTED","This release posts expenses in the organization base currency only. Foreign currency needs an explicit conversion workflow.");}
    private List<Line> generate(Journal j,Snapshot s){
        ledger.requireOpenPeriod(j.getAccountingDate());var mapping=mapping(j);if(mapping.size()!=s.lines().size())throw error(422,"JOURNAL_MAPPING_INVALID","Map exactly one cost account for each approved expense line.");
        var offset=ledger.postingAccount(j.getOffsetAccountId());if(!Set.of("ASSET","LIABILITY").contains(offset.type().name()))throw error(422,"OFFSET_ACCOUNT_INVALID","Choose an asset clearing/cash or liability payable account.");
        LedgerService.TaxView tax=null;if(j.getTaxTreatment().equals("RECOVERABLE")){if(j.getTaxCodeId()==null)throw error(422,"TAX_MAPPING_REQUIRED","Choose an explicit recoverable tax definition.");tax=ledger.postingTax(j.getTaxCodeId());if(new Money(new BigDecimal(s.subtotal()),s.currency()).tax(new BigDecimal(tax.rate())).amount().compareTo(new BigDecimal(s.tax()))!=0)throw error(422,"SOURCE_TAX_MISMATCH","The configured recoverable tax rate does not match the approved source tax.");}
        List<Line> result=new ArrayList<>();for(int i=0;i<mapping.size();i++){
            var src=s.lines().get(i);var cost=ledger.postingAccount(mapping.get(i));if(!Set.of("ASSET","EXPENSE").contains(cost.type().name()))throw error(422,"COST_ACCOUNT_INVALID","Cost lines require active expense or asset accounts.");
            var net=new Money(new BigDecimal(src.net()),s.currency());var inputTax=new Money(new BigDecimal(src.tax()),s.currency());
            if(tax!=null&&net.tax(new BigDecimal(tax.rate())).amount().compareTo(inputTax.amount())!=0)throw error(422,"LINE_TAX_MISMATCH","The recoverable tax definition must match each approved line's tax after currency rounding.");
            if(cost.id().equals(offset.id())||(tax!=null&&tax.accountId().equals(offset.id())))throw error(422,"OFFSET_MAPPING_CONFLICT","The credit offset must differ from every debit account.");
            BigDecimal amount=tax==null?net.add(inputTax).amount():net.amount();if(amount.signum()>0)result.add(line(cost,src.description(),amount,BigDecimal.ZERO,s.currency()));
            if(tax!=null&&inputTax.amount().signum()>0)result.add(line(ledger.postingAccount(tax.accountId()),"Input tax: "+src.description().substring(0,Math.min(229,src.description().length())),inputTax.amount(),BigDecimal.ZERO,s.currency()));
        }
        result.add(line(offset,"Expense payable / clearing",BigDecimal.ZERO,new BigDecimal(s.total()),s.currency()));balance(result,j.getCurrency());return result;
    }
    private Line line(LedgerService.AccountView a,String description,BigDecimal debit,BigDecimal credit,String currency){return new Line(a.id(),a.code(),a.name(),description,money(debit,currency),money(credit,currency));}
    private List<Line> swapped(Journal original){return stored(original).stream().map(l->{ledger.postingAccount(l.accountId());return new Line(l.accountId(),l.accountCode(),l.accountName(),l.description(),l.credit(),l.debit());}).toList();}
    private void validate(Journal j,TenantAccessService.Context c){
        ledger.requireOpenPeriod(j.getAccountingDate());List<Line> expected;
        if(j.getKind().equals("EXPENSE"))expected=generate(j,checkSource(j,c));
        else{var original=journals.findByTenantIdAndId(c.tenantId(),j.getReversesId()).filter(o->o.getStatus().equals("POSTED")&&o.getKind().equals("EXPENSE")).orElseThrow(()->error(409,"REVERSAL_SOURCE_INVALID","The original journal must remain posted."));expected=swapped(original);}
        var actual=stored(j);balance(actual,j.getCurrency());if(actual.size()!=expected.size())throw error(409,"JOURNAL_LINES_CHANGED","The stored lines differ from the deterministic journal.");
        for(int i=0;i<actual.size();i++){var a=actual.get(i);var b=expected.get(i);if(!a.accountId().equals(b.accountId())||!a.debit().equals(b.debit())||!a.credit().equals(b.credit())||!a.description().equals(b.description()))throw error(409,"JOURNAL_LINES_CHANGED","The stored lines differ from the deterministic journal.");}
    }
    private void balance(List<Line> values,String currency){if(values.size()<2||values.size()>101)throw error(422,"JOURNAL_LINES_INVALID","A journal needs between 2 and 101 lines.");BigDecimal debit=BigDecimal.ZERO,credit=BigDecimal.ZERO;for(var l:values){var d=new Money(new BigDecimal(l.debit()),currency).amount();var c=new Money(new BigDecimal(l.credit()),currency).amount();if(d.signum()<0||c.signum()<0||(d.signum()>0)==(c.signum()>0))throw error(422,"JOURNAL_SIDE_INVALID","Every line must have exactly one positive debit or credit.");debit=debit.add(d);credit=credit.add(c);}if(debit.compareTo(credit)!=0||debit.signum()<=0)throw error(422,"JOURNAL_UNBALANCED","Journal debits and credits must balance exactly.");}
    private void replaceLines(Journal j,List<Line> values){balance(values,j.getCurrency());lines.deleteAllByTenantIdAndJournalId(j.getTenantId(),j.getId());lines.flush();int position=0;for(var value:values){var l=new JournalLine();l.setTenantId(j.getTenantId());l.setJournalId(j.getId());l.setPosition(++position);l.setAccountId(value.accountId());l.setAccountCode(value.accountCode());l.setAccountName(value.accountName());l.setDescription(value.description());l.setDebit(new BigDecimal(value.debit()));l.setCredit(new BigDecimal(value.credit()));lines.save(l);}lines.flush();}
    private List<Line> stored(Journal j){return lines.findAllByTenantIdAndJournalIdOrderByPosition(j.getTenantId(),j.getId()).stream().map(l->new Line(l.getAccountId(),l.getAccountCode(),l.getAccountName(),l.getDescription(),money(l.getDebit(),j.getCurrency()),money(l.getCredit(),j.getCurrency()))).toList();}
    private List<String> mapping(Journal j){return json.readValue(j.getMappingJson(),new TypeReference<List<String>>(){});}
    private boolean sameDraft(Journal j,Draft d){return j.getAccountingDate().equals(d.accountingDate())&&Objects.equals(j.getOffsetAccountId(),d.offsetAccountId())&&j.getTaxTreatment().equals(d.taxTreatment().name())&&Objects.equals(j.getTaxCodeId(),blank(d.taxCodeId()))&&mapping(j).equals(d.lineAccountIds())&&j.getReason().equals(d.reason());}
    private boolean replay(Journal j,TenantAccessService.Context c,Action a,String target){if(!j.getStatus().equals(target)||j.getVersion()!=a.version()+1)return false;return events.findAllByTenantIdAndJournalIdOrderByCreatedAtDesc(c.tenantId(),j.getId()).stream().findFirst().filter(e->e.getAction().equals(target)&&e.getActorId().equals(c.actorId())&&e.getComment().equals(a.comment())).isPresent();}
    private Journal find(TenantAccessService.Context c,String id,boolean lock){return (lock?journals.lock(c.tenantId(),id):journals.findByTenantIdAndId(c.tenantId(),id)).orElseThrow(()->error(404,"JOURNAL_NOT_FOUND","The journal was not found."));}
    private void version(Journal j,long v){if(j.getVersion()!=v)throw error(409,"STALE_VERSION","The journal changed. Reload before continuing.");}
    private View view(Journal j,TenantAccessService.Context c){var values=stored(j);BigDecimal debit=BigDecimal.ZERO,credit=BigDecimal.ZERO;for(var l:values){debit=debit.add(new BigDecimal(l.debit()));credit=credit.add(new BigDecimal(l.credit()));}var reversal=journals.findByTenantIdAndReversesId(c.tenantId(),j.getId()).orElse(null);boolean manage=c.permissions().contains(Permission.JOURNAL_MANAGE),draft=j.getStatus().equals("DRAFT"),ready=j.getStatus().equals("READY_FOR_REVIEW"),rejected=j.getStatus().equals("REJECTED"),posted=j.getStatus().equals("POSTED");return new View(j.getId(),j.getNumber()==null?"DRAFT-"+j.getId().substring(0,8).toUpperCase(Locale.ROOT):j.getNumber(),j.getNumber(),j.getExpenseId(),j.getApprovedRunId(),j.getGeneration(),j.getKind(),j.getReversesId(),j.getReplacesId(),reversal==null?null:reversal.getId(),reversal==null?null:reversal.getStatus(),j.getSubmitterId(),j.getCurrency(),j.getAccountingDate(),j.getDescription(),j.getReason(),j.getTaxTreatment(),j.getTaxCodeId(),j.getOffsetAccountId(),mapping(j),j.getStatus(),values,money(debit,j.getCurrency()),money(credit,j.getCurrency()),j.getPreparedBy(),j.getPostedBy(),j.getPostedAt(),manage&&(draft||rejected),manage&&draft,c.permissions().contains(Permission.JOURNAL_POST)&&ready&&!j.getSubmitterId().equals(c.actorId()),manage&&(draft||ready),manage&&(ready||rejected),manage&&posted&&j.getKind().equals("EXPENSE")&&reversal==null,j.getVersion());}
    private void record(Journal j,TenantAccessService.Context c,String action,String comment){var e=new JournalEvent();e.setTenantId(c.tenantId());e.setJournalId(j.getId());e.setActorId(c.actorId());e.setActorName(people.person(c.tenantId(),c.actorId()).orElseThrow().name());e.setAction(action);e.setComment(comment);e.setSnapshotJson(json.writeValueAsString(view(j,c)));events.saveAndFlush(e);audit.record(c.tenantId(),c.actorId(),"JOURNAL_"+action,"JOURNAL",j.getId(),"status="+j.getStatus()+";kind="+j.getKind()+";generation="+j.getGeneration());}
    @Transactional public TrialBalance trialBalance(LocalDate from,LocalDate to){var c=access.context(Permission.JOURNAL_READ);range(from,to);audit.record(c.tenantId(),c.actorId(),"TRIAL_BALANCE_VIEWED","LEDGER",c.tenantId(),"from="+from+";to="+to);BigDecimal debit=BigDecimal.ZERO,credit=BigDecimal.ZERO,nd=BigDecimal.ZERO,nc=BigDecimal.ZERO;List<Balance> result=new ArrayList<>();for(var a:lines.balance(c.tenantId(),from,to)){var net=a.getDebit().subtract(a.getCredit());var d=net.max(BigDecimal.ZERO);var cr=net.negate().max(BigDecimal.ZERO);debit=debit.add(a.getDebit());credit=credit.add(a.getCredit());nd=nd.add(d);nc=nc.add(cr);result.add(new Balance(a.getAccountId(),a.getAccountCode(),reportMoney(a.getDebit(),c.baseCurrency()),reportMoney(a.getCredit(),c.baseCurrency()),reportMoney(d,c.baseCurrency()),reportMoney(cr,c.baseCurrency())));}return new TrialBalance(c.baseCurrency(),from,to,result,reportMoney(debit,c.baseCurrency()),reportMoney(credit,c.baseCurrency()),reportMoney(nd,c.baseCurrency()),reportMoney(nc,c.baseCurrency()),debit.compareTo(credit)==0&&nd.compareTo(nc)==0);}
    @Transactional public String export(LocalDate from,LocalDate to){var c=access.context(Permission.JOURNAL_READ);range(from,to);var rows=lines.export(c.tenantId(),from,to,PageRequest.of(0,10001));if(rows.size()>10000)throw error(422,"EXPORT_LIMIT","Narrow the accounting dates to export at most 10,000 lines.");var csv=new StringBuilder("Journal,Accounting date,Kind,Expense,Currency,Account code,Account name,Description,Debit,Credit\r\n");for(var r:rows){var values=List.of(r.getNumber(),r.getAccountingDate().toString(),r.getKind(),r.getExpenseId(),r.getCurrency(),r.getAccountCode(),r.getAccountName(),r.getDescription(),money(r.getDebit(),r.getCurrency()),money(r.getCredit(),r.getCurrency()));csv.append(values.stream().map(JournalService::csv).collect(java.util.stream.Collectors.joining(","))).append("\r\n");}audit.record(c.tenantId(),c.actorId(),"JOURNAL_LINES_EXPORTED","LEDGER",c.tenantId(),"from="+from+";to="+to+";lines="+rows.size());return csv.toString();}
    private static String csv(String s){String leading=s.stripLeading();if((!leading.isEmpty()&&"=+-@".indexOf(leading.charAt(0))>=0)||(!s.isEmpty()&&(s.charAt(0)=='\t'||s.charAt(0)=='\r'||s.charAt(0)=='\n')))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
    private String money(BigDecimal value,String currency){return new Money(value,currency).amount().toPlainString();}
    private String reportMoney(BigDecimal value,String currency){return value.setScale(java.util.Currency.getInstance(currency).getDefaultFractionDigits(),java.math.RoundingMode.UNNECESSARY).toPlainString();}
    private static void range(LocalDate from,LocalDate to){if(from!=null&&to!=null&&to.isBefore(from))throw error(422,"DATE_RANGE_INVALID","End date precedes start date.");}
    private static PageRequest page(int p,int s){if(p<0||s<1||s>100)throw error(422,"INVALID_PAGE","Use non-negative page and size 1–100.");return PageRequest.of(p,s);}
    private static String blank(String v){return v==null||v.isBlank()?null:v;}
    private static ApiException error(int status,String code,String text){return new ApiException(HttpStatus.valueOf(status),code,text);}
}
