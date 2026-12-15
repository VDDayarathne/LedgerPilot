package com.ledgerpilot.ledgerpilot_backend.expenses.application;

import com.ledgerpilot.ledgerpilot_backend.accounting.application.LedgerService;
import com.ledgerpilot.ledgerpilot_backend.common.domain.Money;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.documents.application.DocumentService;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseContracts.*;
import static com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseSettings.*;

@Service @Transactional(readOnly=true)
public class ExpenseService {
    private static final Set<String> EDITABLE=Set.of("DRAFT","REJECTED","CHANGES_REQUESTED");
    private static final Set<String> STATES=Set.of("DRAFT","SUBMITTED","CHANGES_REQUESTED","REJECTED","APPROVED","CANCELLED");
    private final ExpenseForms forms;
    private final ExpenseRepository expenses;private final RunRepository runs;private final TaskRepository tasks;private final VoteRepository votes;
    private final EventRepository events;private final NotificationRepository notifications;private final ExpenseSettings settings;
    private final DocumentService documents;private final LedgerService ledger;private final ApproverDirectory directory;
    private final TenantAccessService access;private final TenantService tenants;private final AuditService audit;private final ObjectMapper json;
    public ExpenseService(ExpenseRepository e,RunRepository r,TaskRepository t,VoteRepository v,EventRepository h,NotificationRepository n,
            ExpenseForms customForms,ExpenseSettings s,DocumentService d,LedgerService l,ApproverDirectory people,TenantAccessService a,TenantService tenant,AuditService au,ObjectMapper mapper){
        forms=customForms;expenses=e;runs=r;tasks=t;votes=v;events=h;notifications=n;settings=s;documents=d;ledger=l;directory=people;access=a;tenants=tenant;audit=au;json=mapper;
    }
    public Page<DocumentService.ReviewedSource> sources(int page,int size){access.context(Permission.EXPENSE_CREATE);return documents.reviewedSources(page,size);}
    public record ApprovedSource(String runId,Snapshot snapshot){}
    /** Posting port: financial/category data comes from the approved run, never current mutable settings. */
    public ApprovedSource approvedSource(String id){
        var c=access.context(Permission.JOURNAL_READ);
        var e=expenses.findByTenantIdAndId(c.tenantId(),id).orElseThrow(()->notFound());
        if(!"APPROVED".equals(e.getStatus()))throw error(409,"EXPENSE_NOT_APPROVED","Only approved expenses can generate a journal.");
        var r=runs.findByTenantIdAndId(c.tenantId(),e.getActiveRunId()).filter(v->"APPROVED".equals(v.getStatus())).orElseThrow(()->error(409,"EXPENSE_NOT_APPROVED","An approved workflow snapshot is required."));
        return new ApprovedSource(r.getId(),json.readValue(r.getSnapshotJson(),Snapshot.class));
    }
    public Page<ExpenseView> approvedForPosting(int page,int size){var c=access.context(Permission.JOURNAL_READ);return expenses.search(c.tenantId(),c.actorId(),true,"APPROVED","","",null,null,"%",page(page,size)).map(e->view(e,c));}
    public Summary summary(){
        var c=access.context(Permission.EXPENSE_READ);boolean all=c.permissions().contains(Permission.EXPENSE_READ_ALL);
        Map<String,Long> counts=new TreeMap<>();STATES.forEach(s->counts.put(s,0L));expenses.counts(c.tenantId(),c.actorId(),all).forEach(v->counts.put(v.getStatus(),v.getCount()));
        return new Summary(counts,expenses.totals(c.tenantId(),c.actorId(),all).stream().map(t->new Totals(t.getCurrency(),money(t.getDraft(),t.getCurrency()),money(t.getSubmitted(),t.getCurrency()),money(t.getApproved(),t.getCurrency()))).toList(),
                notifications.countByTenantIdAndRecipientIdAndReadAtIsNull(c.tenantId(),c.actorId()));
    }
    public Page<ExpenseView> list(String status,String query,String category,String department,LocalDate fromDate,LocalDate toDate,int page,int size){
        var c=access.context(Permission.EXPENSE_READ);if(!status.isEmpty()&&!STATES.contains(status))throw error(400,"EXPENSE_STATUS_INVALID","Unknown expense status.");
        if(fromDate!=null&&toDate!=null&&toDate.isBefore(fromDate))throw error(422,"DATE_RANGE_INVALID","End date precedes start date.");
        String term="%"+query.toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";
        return expenses.search(c.tenantId(),c.actorId(),c.permissions().contains(Permission.EXPENSE_READ_ALL),status,category,department,fromDate,toDate,term,page(page,size)).map(e->view(e,c));
    }
    public Page<ExpenseView> list(String status,String query,String category,String department,LocalDate fromDate,LocalDate toDate,int page,int size,String sort){
        var c=access.context(Permission.EXPENSE_READ);if(!status.isEmpty()&&!STATES.contains(status))throw error(400,"EXPENSE_STATUS_INVALID","Unknown expense status.");
        if(fromDate!=null&&toDate!=null&&toDate.isBefore(fromDate))throw error(422,"DATE_RANGE_INVALID","End date precedes start date.");
        String term="%"+query.toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";
        return expenses.searchSorted(c.tenantId(),c.actorId(),c.permissions().contains(Permission.EXPENSE_READ_ALL),status,category,department,fromDate,toDate,term,com.ledgerpilot.ledgerpilot_backend.common.api.ListSort.apply(page(page,size),sort,"createdAt,desc",java.util.Map.of("merchant","merchant","date","expenseDate","total","total","status","status","createdAt","createdAt"))).map(e->view(e,c));
    }
    public Detail detail(String id){
        var c=access.context(Permission.EXPENSE_READ);var e=visible(c,id,false);var person=directory.person(c.tenantId(),c.actorId()).orElseThrow(()->notFound());
        var history=events.findAllByTenantIdAndExpenseIdOrderByCreatedAtDesc(c.tenantId(),id).stream()
                .map(h->new HistoryView(h.getId(),h.getActorId(),h.getActorName(),h.getAction(),h.getComment(),json.readTree(h.getSnapshotJson()),h.getCreatedAt())).toList();
        var attempts=runs.findAllByTenantIdAndExpenseIdOrderByNumberDesc(c.tenantId(),id).stream().map(r->{
            var spec=settings.definition(policyShell(r));
            var slots=tasks.findAllByTenantIdAndRunIdOrderByStageAscAssigneeNameAsc(c.tenantId(),r.getId()).stream().map(t->{
                boolean active="SUBMITTED".equals(e.getStatus())&&Objects.equals(e.getActiveRunId(),r.getId())&&"SUBMITTED".equals(r.getStatus())&&t.getStage()==r.getCurrentStage()&&"PENDING".equals(t.getStatus());
                boolean canVote=active&&eligibleActor(person,t,e)&&!votes.existsByTenantIdAndRunIdAndStageAndActorId(c.tenantId(),r.getId(),t.getStage(),c.actorId());
                return new TaskView(t.getId(),t.getStage(),t.getAssigneeId(),t.getAssigneeName(),t.getDelegateId(),t.getDelegateName(),t.getRequiredRole(),t.getStatus(),canVote,
                        active&&spec.allowDelegation()&&t.getAssigneeId().equals(c.actorId())&&c.permissions().contains(Permission.EXPENSE_APPROVE)&&!e.getSubmitterId().equals(c.actorId()),t.getRemindersSent());
            }).toList();
            var decisions=votes.findAllByTenantIdAndRunIdOrderByCreatedAtAsc(c.tenantId(),r.getId()).stream().map(v->new VoteView(v.getId(),v.getTaskId(),v.getStage(),v.getActorId(),v.getActorName(),v.getDecision(),v.getComment(),v.getCreatedAt())).toList();
            return new RunView(r.getId(),r.getNumber(),r.getPolicyId(),r.getStatus(),r.getCurrentStage(),spec,json.readTree(r.getSnapshotJson()),slots,decisions,r.getRoutingJson()==null?null:json.readValue(r.getRoutingJson(),WorkflowContracts.Preview.class));
        }).toList();
        return new Detail(view(e,c),attempts,history);
    }
    public WorkflowContracts.Preview workflowPreview(String id){var c=access.context(Permission.EXPENSE_READ);var expense=visible(c,id,false);if(!EDITABLE.contains(expense.getStatus()))throw error(409,"WORKFLOW_PREVIEW_DRAFT_REQUIRED","Preview an editable draft; existing attempts show their saved routing evidence.");return settings.plan(expense);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExpenseView create(CreateExpense command){
        var c=tenants.lockForOperation(Permission.EXPENSE_CREATE);var source=documents.reviewedSource(command.documentId());
        var existing=expenses.findByTenantIdAndDocumentId(c.tenantId(),command.documentId());
        if(existing.isPresent()){
            var e=existing.get();
            if(e.getSubmitterId().equals(c.actorId())&&sameFields(e,command.fields()))return view(e,c);
            throw error(409,"EXPENSE_SOURCE_ALREADY_USED","This reviewed document already belongs to an expense.");
        }
        var e=new ExpenseRecord();e.setTenantId(c.tenantId());e.setSubmitterId(c.actorId());e.setSubmitterName(person(c).name());
        e.setDocumentId(source.documentId());e.setReviewId(source.reviewId());e.setSourceHash(source.sha256());e.setMerchant(source.merchant());e.setExpenseDate(source.date());e.setCurrency(source.currency());
        e.setSubtotal(new BigDecimal(source.subtotal()));e.setTax(new BigDecimal(source.tax()));e.setTotal(new BigDecimal(source.total()));
        apply(e,command.fields(),c);e=expenses.saveAndFlush(e);record(e,c,"CREATED","Draft created from a reviewed document.");return view(e,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExpenseView update(String id,UpdateExpense command){
        var c=tenants.lockForOperation(Permission.EXPENSE_CREATE);var e=owned(c,id);version(e.getVersion(),command.version());
        if(!EDITABLE.contains(e.getStatus()))throw error(409,"EXPENSE_EDIT_DENIED","Withdraw a submitted claim before editing. Approved expenses are preserved.");
        apply(e,command.fields(),c);e.setStatus("DRAFT");expenses.flush();record(e,c,"DRAFT_UPDATED","Draft fields updated; previous approval attempts remain historical.");return view(e,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExpenseView submit(String id,Action command){
        var c=tenants.lockForOperation(Permission.EXPENSE_CREATE);var e=owned(c,id);version(e.getVersion(),command.version());
        if(!"DRAFT".equals(e.getStatus()))throw error(409,"EXPENSE_SUBMIT_DENIED","Save an editable draft before submitting.");
        var source=documents.reviewedSource(e.getDocumentId());if(!source.reviewId().equals(e.getReviewId())||!source.sha256().equals(e.getSourceHash()))throw error(409,"SOURCE_REVIEW_CHANGED","The reviewed source changed.");
        validateDimensions(e,c);
        validateCustom(e,true,true);
        if(expenses.conflictingSource(c.tenantId(),e.getSourceHash(),id))throw error(409,"DUPLICATE_EXPENSE_SOURCE","Another submitted or approved expense uses identical source content.");
        var plan=settings.plan(e);if(!plan.ready())throw error(422,plan.code(),plan.message());var spec=plan.execution();
        var assignments=plan.stages().stream().filter(WorkflowContracts.Stage::included).map(WorkflowContracts.Stage::approvers).toList();
        e.setSubmissions(e.getSubmissions()+1);e.setStatus("SUBMITTED");
        var run=new ApprovalRun();run.setTenantId(c.tenantId());run.setExpenseId(id);run.setPolicyId(plan.policyId());run.setNumber(e.getSubmissions());
        run.setPolicyJson(json.writeValueAsString(spec));run.setRoutingJson(json.writeValueAsString(plan));run.setSnapshotJson(json.writeValueAsString(snapshot(e)));run=runs.saveAndFlush(run);e.setActiveRunId(run.getId());
        for(int index=0;index<assignments.size();index++)for(var p:assignments.get(index)){
            var t=new ApprovalTask();t.setTenantId(c.tenantId());t.setRunId(run.getId());t.setStage(index+1);t.setAssigneeId(p.userId());t.setAssigneeName(p.name());t.setRequiredRole(spec.stages().get(index).role());
            t.setReminderHours(spec.reminderHours());t.setMaxReminders(spec.maxReminders());if(index==0)t.setNextReminderAt(Instant.now().plusSeconds(spec.reminderHours()*3600L));t=tasks.saveAndFlush(t);
            if(index==0)notify(e,p.userId(),"An expense is waiting for your approval.","assigned:"+t.getId());
        }
        expenses.flush();record(e,c,"SUBMITTED",command.comment());return view(e,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExpenseView cancel(String id,Action command){
        var c=tenants.lockForOperation(Permission.EXPENSE_CREATE);var e=owned(c,id);version(e.getVersion(),command.version());
        if(!EDITABLE.contains(e.getStatus())&&!"SUBMITTED".equals(e.getStatus()))throw error(409,"EXPENSE_CANCEL_DENIED","This expense cannot be cancelled.");
        if("SUBMITTED".equals(e.getStatus()))closeRun(e,"CANCELLED");e.setStatus("CANCELLED");expenses.flush();record(e,c,"CANCELLED",command.comment());return view(e,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExpenseView reopen(String id,Action command){
        var c=tenants.lockForOperation(Permission.EXPENSE_CREATE);var e=owned(c,id);version(e.getVersion(),command.version());
        if(!"CANCELLED".equals(e.getStatus()))throw error(409,"EXPENSE_REOPEN_DENIED","Only a cancelled draft can be reopened.");
        e.setStatus("DRAFT");expenses.flush();record(e,c,"REOPENED",command.comment());return view(e,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExpenseView decide(String id,VoteCommand command){
        var c=tenants.lockForOperation(Permission.EXPENSE_APPROVE);var e=visible(c,id,true);version(e.getVersion(),command.version());var run=activeRun(e);
        var t=tasks.findByTenantIdAndRunIdAndId(c.tenantId(),run.getId(),command.taskId()).orElseThrow(()->notFound());
        if(t.getStage()!=run.getCurrentStage()||!"PENDING".equals(t.getStatus()))throw error(409,"APPROVAL_TASK_INACTIVE","This approval slot is not active.");
        var actor=person(c);if(e.getSubmitterId().equals(c.actorId()))throw error(403,"SELF_APPROVAL_DENIED","You cannot approve, reject, or review your own submitted expense.");
        if(!eligibleActor(actor,t,e))throw error(403,"APPROVAL_ASSIGNMENT_DENIED","You are not the currently authorized assignee for this stage.");
        if(votes.existsByTenantIdAndRunIdAndStageAndActorId(c.tenantId(),run.getId(),t.getStage(),c.actorId()))throw error(409,"APPROVAL_ALREADY_VOTED","One person can vote only once per stage.");
        var vote=new ApprovalVote();vote.setTenantId(c.tenantId());vote.setRunId(run.getId());vote.setTaskId(t.getId());vote.setActorId(c.actorId());vote.setActorName(actor.name());vote.setStage(t.getStage());vote.setDecision(command.decision().name());vote.setComment(command.comment());votes.saveAndFlush(vote);
        t.setStatus(command.decision().name());t.setNextReminderAt(null);
        if(command.decision()!=Decision.APPROVE){String status=command.decision()==Decision.REJECT?"REJECTED":"CHANGES_REQUESTED";closeRun(e,status);e.setStatus(status);notify(e,e.getSubmitterId(),status.equals("REJECTED")?"Your expense was rejected. Read the review comment.":"More information was requested for your expense.","decision:"+vote.getId());}
        else {
            var spec=settings.definition(policyShell(run));
            long approved=votes.countByTenantIdAndRunIdAndStageAndDecision(c.tenantId(),run.getId(),run.getCurrentStage(),"APPROVE");
            if(approved>=spec.stages().get(run.getCurrentStage()-1).requiredVotes()){
                var all=tasks.findAllByTenantIdAndRunIdOrderByStageAscAssigneeNameAsc(c.tenantId(),run.getId());
                for(var slot:all)if(slot.getStage()==run.getCurrentStage()&&"PENDING".equals(slot.getStatus())){slot.setStatus("NOT_REQUIRED");slot.setNextReminderAt(null);}
                if(run.getCurrentStage()==spec.stages().size()){run.setStatus("APPROVED");e.setStatus("APPROVED");notify(e,e.getSubmitterId(),"Your expense completed its approval workflow.","approved:"+run.getId());}
                else {run.setCurrentStage(run.getCurrentStage()+1);for(var slot:all)if(slot.getStage()==run.getCurrentStage()){
                    slot.setNextReminderAt(Instant.now().plusSeconds(slot.getReminderHours()*3600L));notify(e,slot.effectiveAssignee(),"An expense reached your approval stage.","assigned:"+slot.getId());
                }}
            }
        }
        // Every vote changes the aggregate version, even when quorum is not yet reached.
        e.setActivitySequence(e.getActivitySequence()+1);expenses.flush();record(e,c,command.decision().name(),command.comment());return view(e,c);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ExpenseView delegate(String id,DelegateCommand command){
        var c=tenants.lockForOperation(Permission.EXPENSE_APPROVE);var e=visible(c,id,true);version(e.getVersion(),command.version());var run=activeRun(e);var spec=settings.definition(policyShell(run));
        var t=tasks.findByTenantIdAndRunIdAndId(c.tenantId(),run.getId(),command.taskId()).orElseThrow(()->notFound());
        if(!spec.allowDelegation()||!t.getAssigneeId().equals(c.actorId())||e.getSubmitterId().equals(c.actorId())||t.getStage()!=run.getCurrentStage()||!"PENDING".equals(t.getStatus()))throw error(403,"DELEGATION_DENIED","Only an eligible original assignee can delegate an active slot when the policy allows it.");
        var original=person(c);if(!original.role().permissions().contains(Permission.EXPENSE_APPROVE)||(t.getRequiredRole()!=null&&original.role()!=t.getRequiredRole()))throw error(403,"DELEGATION_DENIED","Your current role no longer qualifies for this slot.");
        String target=blank(command.targetUserId());
        if(target==null){if(t.getDelegateId()==null)throw error(409,"DELEGATION_UNCHANGED","This slot is not delegated.");t.setDelegateId(null);t.setDelegateName(null);}
        else {
            if(t.getDelegateId()!=null)throw error(409,"DELEGATION_ALREADY_SET","Revoke the current delegation before selecting another person.");
            var p=directory.person(c.tenantId(),target).orElseThrow(()->notFound());
            if(target.equals(e.getSubmitterId())||target.equals(c.actorId())||!p.role().permissions().contains(Permission.EXPENSE_APPROVE)||(t.getRequiredRole()!=null&&p.role()!=t.getRequiredRole()))throw error(422,"DELEGATE_INELIGIBLE","Choose another active approver who meets this stage's role requirement.");
            boolean occupied=tasks.findAllByTenantIdAndRunIdOrderByStageAscAssigneeNameAsc(c.tenantId(),run.getId()).stream().anyMatch(other->other.getStage()==t.getStage()&&(target.equals(other.getAssigneeId())||target.equals(other.getDelegateId())));
            if(occupied||votes.existsByTenantIdAndRunIdAndStageAndActorId(c.tenantId(),run.getId(),t.getStage(),target))throw error(422,"DELEGATE_ALREADY_ASSIGNED","A person cannot hold or vote in multiple slots of one stage.");
            t.setDelegateId(target);t.setDelegateName(p.name());notify(e,target,"An approval slot was delegated to you.","delegated:"+t.getId()+":"+UUID.randomUUID());
        }
        t.setNextReminderAt(Instant.now().plusSeconds(t.getReminderHours()*3600L));e.setActivitySequence(e.getActivitySequence()+1);expenses.flush();record(e,c,target==null?"DELEGATION_REVOKED":"DELEGATED",command.comment());return view(e,c);
    }
    public Page<ApprovalItem> inbox(int page,int size){
        var c=access.context(Permission.EXPENSE_APPROVE);
        return tasks.inbox(c.tenantId(),c.actorId(),page(page,size)).map(t->{var r=runs.findByTenantIdAndId(c.tenantId(),t.getRunId()).orElseThrow();var e=expenses.findByTenantIdAndId(c.tenantId(),r.getExpenseId()).orElseThrow();var spec=settings.definition(policyShell(r));
            return new ApprovalItem(t.getId(),e.getId(),reference(e),e.getMerchant(),e.getSubmitterName(),e.getCurrency(),money(e.getTotal(),e.getCurrency()),t.getStage(),spec.stages().get(t.getStage()-1).name(),t.getCreatedAt());});
    }
    public Page<NotificationView> notifications(int page,int size){var c=access.context(Permission.EXPENSE_READ);return notifications.findAllByTenantIdAndRecipientIdOrderByCreatedAtDesc(c.tenantId(),c.actorId(),page(page,size)).map(n->new NotificationView(n.getId(),n.getExpenseId(),n.getMessage(),n.getReadAt()!=null,n.getCreatedAt()));}
    @Transactional public void readNotification(String id){var c=access.context(Permission.EXPENSE_READ);var n=notifications.findByTenantIdAndRecipientIdAndId(c.tenantId(),c.actorId(),id).orElseThrow(()->notFound());if(n.getReadAt()==null)n.setReadAt(Instant.now());}

    private void apply(ExpenseRecord e,DraftFields r,TenantAccessService.Context c){
        e.setDescription(r.description());e.setProject(blank(r.project()));e.setCategoryId(r.categoryId());e.setDepartmentId(blank(r.departmentId()));validateDimensions(e,c);
        List<Line> canonical=new ArrayList<>();BigDecimal net=BigDecimal.ZERO,tax=BigDecimal.ZERO;
        try{for(var line:r.lines()){
            var n=new Money(new BigDecimal(line.net()),e.getCurrency());var t=new Money(new BigDecimal(line.tax()),e.getCurrency());
            if(n.amount().signum()<0||t.amount().signum()<0||n.add(t).amount().signum()<=0)throw new IllegalArgumentException();
            net=net.add(n.amount());tax=tax.add(t.amount());canonical.add(new Line(line.description(),n.amount().toPlainString(),t.amount().toPlainString()));
        }}catch(IllegalArgumentException|ArithmeticException ex){throw error(422,"EXPENSE_LINE_INVALID","Use positive line totals and exact currency precision.");}
        if(net.compareTo(e.getSubtotal())!=0||tax.compareTo(e.getTax())!=0)throw error(422,"EXPENSE_LINES_MISMATCH","Line net and tax amounts must equal the reviewed source subtotal and tax.");
        e.setLinesJson(json.writeValueAsString(canonical));
        e.setFormRevisionId(r.formRevisionId());e.setCustomValuesJson(json.writeValueAsString(r.customValues()));validateCustom(e,false,true);
    }
    private Map<String,String> customValues(ExpenseRecord e){return e.getCustomValuesJson()==null?Map.of():json.readValue(e.getCustomValuesJson(),new TypeReference<Map<String,String>>(){});}
    private FormContracts.Evidence customEvidence(ExpenseRecord e,boolean submission,boolean requireCurrent){return forms.evaluate(e.getTenantId(),e.getFormRevisionId(),customValues(e),new FormContracts.Context(e.getCategoryId(),e.getDepartmentId(),e.getCurrency(),e.getTotal().toPlainString()),submission,requireCurrent);}
    private void validateCustom(ExpenseRecord e,boolean submission,boolean requireCurrent){var evidence=customEvidence(e,submission,requireCurrent);if(evidence!=null&&!evidence.validation().valid())throw new com.ledgerpilot.ledgerpilot_backend.common.api.ApiException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,"EXPENSE_FIELD_VALIDATION","Correct the custom expense fields before "+(submission?"submitting.":"saving."),evidence.validation().errors());}
    private void validateDimensions(ExpenseRecord e,TenantAccessService.Context c){var category=settings.category(c.tenantId(),e.getCategoryId());if(!category.isActive())throw error(409,"EXPENSE_CATEGORY_INACTIVE","Choose an active expense category.");ledger.expenseAccount(c,category.getAccountId());if(e.getDepartmentId()!=null&&!settings.department(c.tenantId(),e.getDepartmentId()).isActive())throw error(409,"EXPENSE_DEPARTMENT_INACTIVE","Choose an active department.");}
    private boolean sameFields(ExpenseRecord e,DraftFields r){
        if(!Objects.equals(e.getFormRevisionId(),r.formRevisionId())||!customValues(e).equals(r.customValues()))return false;
        if(!e.getDescription().equals(r.description())||!e.getCategoryId().equals(r.categoryId())||!Objects.equals(e.getDepartmentId(),blank(r.departmentId()))||!Objects.equals(e.getProject(),blank(r.project())))return false;
        try{
            var canonical=r.lines().stream().map(l->new Line(l.description(),new Money(new BigDecimal(l.net()),e.getCurrency()).amount().toPlainString(),new Money(new BigDecimal(l.tax()),e.getCurrency()).amount().toPlainString())).toList();
            return lines(e).equals(canonical);
        }catch(IllegalArgumentException|ArithmeticException ex){return false;}
    }
    private List<Line> lines(ExpenseRecord e){return json.readValue(e.getLinesJson(),new TypeReference<List<Line>>(){});}
    private ExpenseRecord visible(TenantAccessService.Context c,String id,boolean lock){var e=(lock?expenses.lock(c.tenantId(),id):expenses.findByTenantIdAndId(c.tenantId(),id)).orElseThrow(()->notFound());if(!c.permissions().contains(Permission.EXPENSE_READ_ALL)&&!e.getSubmitterId().equals(c.actorId()))throw notFound();return e;}
    private ExpenseRecord owned(TenantAccessService.Context c,String id){var e=visible(c,id,true);if(!e.getSubmitterId().equals(c.actorId()))throw error(403,"EXPENSE_OWNER_REQUIRED","Only the submitter can change or submit this expense.");return e;}
    private ApproverDirectory.Person person(TenantAccessService.Context c){return directory.person(c.tenantId(),c.actorId()).orElseThrow(()->error(403,"TENANT_ACCESS_DENIED","Active organization access is required."));}
    private ApprovalRun activeRun(ExpenseRecord e){if(!"SUBMITTED".equals(e.getStatus())||e.getActiveRunId()==null)throw error(409,"APPROVAL_RUN_INACTIVE","This expense is not awaiting approval.");return runs.findByTenantIdAndId(e.getTenantId(),e.getActiveRunId()).filter(r->r.getStatus().equals("SUBMITTED")).orElseThrow(()->error(409,"APPROVAL_RUN_INACTIVE","This approval attempt is closed."));}
    private ApprovalPolicy policyShell(ApprovalRun run){var p=new ApprovalPolicy();p.setDefinitionJson(run.getPolicyJson());return p;}
    private boolean eligibleActor(ApproverDirectory.Person actor,ApprovalTask t,ExpenseRecord e){return actor.userId().equals(t.effectiveAssignee())&&!actor.userId().equals(e.getSubmitterId())&&actor.role().permissions().contains(Permission.EXPENSE_APPROVE)&&(t.getRequiredRole()==null||actor.role()==t.getRequiredRole());}
    private void closeRun(ExpenseRecord e,String status){var r=runs.findByTenantIdAndId(e.getTenantId(),e.getActiveRunId()).orElseThrow();r.setStatus(status);for(var t:tasks.findAllByTenantIdAndRunIdOrderByStageAscAssigneeNameAsc(e.getTenantId(),r.getId()))if("PENDING".equals(t.getStatus())){t.setStatus("CANCELLED");t.setNextReminderAt(null);}}
    private Snapshot snapshot(ExpenseRecord e){var category=settings.category(e.getTenantId(),e.getCategoryId());var department=e.getDepartmentId()==null?null:settings.department(e.getTenantId(),e.getDepartmentId());return new Snapshot(e.getId(),e.getDocumentId(),e.getReviewId(),e.getSourceHash(),e.getSubmitterId(),e.getMerchant(),e.getExpenseDate(),e.getCurrency(),money(e.getSubtotal(),e.getCurrency()),money(e.getTax(),e.getCurrency()),money(e.getTotal(),e.getCurrency()),e.getDescription(),e.getProject(),category.getId(),category.getCode(),category.getName(),category.getAccountId(),e.getDepartmentId(),department==null?null:department.getName(),lines(e),customEvidence(e,true,false));}
    private void record(ExpenseRecord e,TenantAccessService.Context c,String action,String comment){var h=new ExpenseEvent();h.setTenantId(c.tenantId());h.setExpenseId(e.getId());h.setActorId(c.actorId());h.setActorName(person(c).name());h.setAction(action);h.setComment(comment);h.setSnapshotJson(json.writeValueAsString(snapshot(e)));events.save(h);audit.record(c.tenantId(),c.actorId(),"EXPENSE_"+action,"EXPENSE",e.getId(),"status="+e.getStatus()+";submission="+e.getSubmissions());}
    private void notify(ExpenseRecord e,String user,String message,String key){if(notifications.existsByTenantIdAndDedupeKey(e.getTenantId(),key))return;var n=new ExpenseNotification();n.setTenantId(e.getTenantId());n.setExpenseId(e.getId());n.setRecipientId(user);n.setMessage(message);n.setDedupeKey(key);notifications.save(n);}
    private ExpenseView view(ExpenseRecord e,TenantAccessService.Context c){var category=settings.category(e.getTenantId(),e.getCategoryId());var department=e.getDepartmentId()==null?null:settings.department(e.getTenantId(),e.getDepartmentId());boolean own=c.actorId().equals(e.getSubmitterId())&&c.permissions().contains(Permission.EXPENSE_CREATE);return new ExpenseView(e.getId(),reference(e),e.getSubmitterId(),e.getSubmitterName(),e.getDocumentId(),e.getReviewId(),e.getMerchant(),e.getExpenseDate(),e.getCurrency(),money(e.getSubtotal(),e.getCurrency()),money(e.getTax(),e.getCurrency()),money(e.getTotal(),e.getCurrency()),e.getDescription(),e.getProject(),e.getCategoryId(),category.getName(),e.getDepartmentId(),department==null?null:department.getName(),lines(e),e.getStatus(),e.getSubmissions(),e.getActiveRunId(),expenses.conflictingSource(e.getTenantId(),e.getSourceHash(),e.getId()),own&&EDITABLE.contains(e.getStatus()),own&&e.getStatus().equals("DRAFT"),own&&(EDITABLE.contains(e.getStatus())||e.getStatus().equals("SUBMITTED")),e.getVersion(),e.getCreatedAt(),customEvidence(e,false,false));}
    private String reference(ExpenseRecord e){return "EXP-"+e.getId().substring(0,8).toUpperCase(Locale.ROOT);}
    private String money(BigDecimal value,String currency){return new Money(value,currency).amount().toPlainString();}
}

