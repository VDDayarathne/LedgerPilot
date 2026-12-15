package com.ledgerpilot.ledgerpilot_backend.expenses.application;

import com.ledgerpilot.ledgerpilot_backend.accounting.application.LedgerService;
import com.ledgerpilot.ledgerpilot_backend.common.domain.Money;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseContracts.*;

@Service @Transactional(readOnly=true)
public class ExpenseSettings {
    private final ApprovalRouting routing;private final ExpenseFieldRules fieldRules;
    private final CategoryRepository categories;private final DepartmentRepository departments;private final PolicyRepository policies;
    private final TenantAccessService access;private final TenantService tenants;private final ApproverDirectory directory;private final LedgerService ledger;
    private final AuditService audit;private final ObjectMapper json;
    public ExpenseSettings(ApprovalRouting planner,ExpenseFieldRules rules,CategoryRepository c,DepartmentRepository d,PolicyRepository p,TenantAccessService a,TenantService t,ApproverDirectory people,LedgerService l,AuditService au,ObjectMapper mapper){
        routing=planner;fieldRules=rules;categories=c;departments=d;policies=p;access=a;tenants=t;directory=people;ledger=l;audit=au;json=mapper;
    }
    public Configuration configuration(){
        var c=access.context(Permission.EXPENSE_READ);
        return new Configuration(categories.findAllByTenantIdOrderByCodeAsc(c.tenantId()).stream().map(this::view).toList(),
                departments.findAllByTenantIdOrderByCodeAsc(c.tenantId()).stream().map(this::view).toList(),directory.eligible(c.tenantId(),null,List.of()),
                c.permissions().contains(Permission.EXPENSE_CREATE),c.permissions().contains(Permission.EXPENSE_APPROVE),c.permissions().contains(Permission.EXPENSE_CONFIGURE),c.permissions().contains(Permission.EXPENSE_CONFIGURE)?directory.submitters(c.tenantId()):List.of());
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public CategoryView category(CategoryCommand r){
        var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);ledger.expenseAccount(c,r.accountId());
        if(categories.existsByTenantIdAndCode(c.tenantId(),r.code()))throw error(409,"CATEGORY_CODE_EXISTS","This category code is already used.");
        var category=categories.saveAndFlush(new ExpenseCategory(c.tenantId(),r.code(),r.name().trim(),r.accountId()));
        audit.record(c.tenantId(),c.actorId(),"EXPENSE_CATEGORY_CREATED","EXPENSE_CATEGORY",category.getId(),"code="+r.code());return view(category);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public CategoryView categoryState(String id,SettingState r){
        var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);var category=category(c.tenantId(),id);version(category.getVersion(),r.version());
        if(r.active())ledger.expenseAccount(c,category.getAccountId());category.setName(r.name().trim());category.setActive(r.active());categories.flush();
        audit.record(c.tenantId(),c.actorId(),"EXPENSE_CATEGORY_UPDATED","EXPENSE_CATEGORY",id,"active="+r.active());return view(category);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public DepartmentView department(DepartmentCommand r){
        var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);
        if(departments.existsByTenantIdAndCode(c.tenantId(),r.code()))throw error(409,"DEPARTMENT_CODE_EXISTS","This department code is already used.");
        var d=departments.saveAndFlush(new ExpenseDepartment(c.tenantId(),r.code(),r.name().trim()));
        audit.record(c.tenantId(),c.actorId(),"EXPENSE_DEPARTMENT_CREATED","EXPENSE_DEPARTMENT",d.getId(),"code="+r.code());return view(d);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public DepartmentView departmentState(String id,SettingState r){
        var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);var d=department(c.tenantId(),id);version(d.getVersion(),r.version());d.setName(r.name().trim());d.setActive(r.active());departments.flush();
        audit.record(c.tenantId(),c.actorId(),"EXPENSE_DEPARTMENT_UPDATED","EXPENSE_DEPARTMENT",id,"active="+r.active());return view(d);
    }
    public Page<PolicyView> policies(int page,int size){var c=access.context(Permission.EXPENSE_READ);return policies.findAllByTenantIdOrderByCreatedAtDesc(c.tenantId(),page(page,size)).map(this::view);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public PolicyView publish(PolicyCommand r){
        var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);PolicySpec spec=validate(c,r.definition());
        var p=new ApprovalPolicy();p.setTenantId(c.tenantId());p.setFamilyId(UUID.randomUUID().toString());p.setRevision(1);
        if(r.replacesId()!=null&&!r.replacesId().isBlank()){
            var previous=policies.findByTenantIdAndId(c.tenantId(),r.replacesId()).orElseThrow(()->notFound());
            if(r.expectedVersion()==null)throw error(400,"POLICY_VERSION_REQUIRED","Supply the latest policy version.");version(previous.getVersion(),r.expectedVersion());
            if(!policies.findFirstByTenantIdAndFamilyIdOrderByRevisionDesc(c.tenantId(),previous.getFamilyId()).orElseThrow().getId().equals(previous.getId()))
                throw error(409,"POLICY_REVISION_STALE","Revise the latest policy revision.");
            previous.setActive(false);p.setFamilyId(previous.getFamilyId());p.setRevision(previous.getRevision()+1);
        }
        if(policies.findAllByTenantIdAndActiveTrueOrderByPriorityAsc(c.tenantId()).size()>=50)throw error(422,"POLICY_LIMIT","Use at most 50 active policies.");
        p.setName(spec.name());p.setPriority(spec.priority());p.setCurrency(spec.currency());p.setDefinitionJson(json.writeValueAsString(spec));p=policies.saveAndFlush(p);
        audit.record(c.tenantId(),c.actorId(),"EXPENSE_POLICY_PUBLISHED","APPROVAL_POLICY",p.getId(),"revision="+p.getRevision()+";priority="+p.getPriority());return view(p);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public PolicyView policyState(String id,PolicyState r){
        var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);var p=policies.findByTenantIdAndId(c.tenantId(),id).orElseThrow(()->notFound());version(p.getVersion(),r.version());
        if(!policies.findFirstByTenantIdAndFamilyIdOrderByRevisionDesc(c.tenantId(),p.getFamilyId()).orElseThrow().getId().equals(id))throw error(409,"POLICY_REVISION_STALE","Only the latest revision can be activated.");
        if(r.active()){
            validate(c,definition(p));
            if(!p.isActive()&&policies.findAllByTenantIdAndActiveTrueOrderByPriorityAsc(c.tenantId()).size()>=50)throw error(422,"POLICY_LIMIT","Use at most 50 active policies.");
        }p.setActive(r.active());policies.flush();
        audit.record(c.tenantId(),c.actorId(),"EXPENSE_POLICY_STATE_CHANGED","APPROVAL_POLICY",id,"active="+r.active());return view(p);
    }
    public PolicySpec definition(ApprovalPolicy p){return json.readValue(p.getDefinitionJson(),PolicySpec.class);}
    public WorkflowContracts.Preview plan(ExpenseRecord expense){return routing.plan(expense.getTenantId(),new WorkflowContracts.Context(expense.getCategoryId(),expense.getDepartmentId(),expense.getCurrency(),expense.getTotal().toPlainString(),expense.getSubmitterId()),null,null);}
    public WorkflowContracts.Preview preview(WorkflowContracts.PreviewCommand input){
        var c=access.context(Permission.EXPENSE_CONFIGURE);var context=input.context();category(c.tenantId(),context.categoryId());if(blank(context.departmentId())!=null)department(c.tenantId(),context.departmentId());
        var submitter=directory.person(c.tenantId(),context.submitterId()).filter(p->p.role().permissions().contains(Permission.EXPENSE_CREATE)).orElseThrow(()->notFound());
        try{new Money(new BigDecimal(context.total()),context.currency());}catch(IllegalArgumentException|ArithmeticException ex){throw error(422,"WORKFLOW_PREVIEW_AMOUNT","Use exact source currency precision.");}
        PolicySpec candidate=null;String family=null;if(input.candidate()!=null){candidate=validate(c,input.candidate().definition());if(blank(input.candidate().replacesId())!=null){var previous=policies.findByTenantIdAndId(c.tenantId(),input.candidate().replacesId()).orElseThrow(()->notFound());if(input.candidate().expectedVersion()==null)throw error(400,"POLICY_VERSION_REQUIRED","Supply the latest policy version.");version(previous.getVersion(),input.candidate().expectedVersion());if(!policies.findFirstByTenantIdAndFamilyIdOrderByRevisionDesc(c.tenantId(),previous.getFamilyId()).orElseThrow().getId().equals(previous.getId()))throw error(409,"POLICY_REVISION_STALE","Preview a revision of the latest policy.");family=previous.getFamilyId();}}
        return routing.plan(c.tenantId(),context,candidate,family);
    }
    private void validateConditions(String tenant,FormContracts.Conditions conditions){fieldRules.validateConditions(conditions);if(conditions!=null)for(var condition:conditions.conditions()){if(condition.fact().equals("categoryId"))category(tenant,condition.value());if(condition.fact().equals("departmentId"))department(tenant,condition.value());}}
    private PolicySpec validate(TenantAccessService.Context c,PolicySpec s){
        try{
            var min=new Money(new BigDecimal(s.minimum()),s.currency());
            if(min.amount().signum()<0)throw new IllegalArgumentException();
            if(s.maximum()!=null&&new Money(new BigDecimal(s.maximum()),s.currency()).amount().compareTo(min.amount())<=0)throw new IllegalArgumentException();
        }catch(IllegalArgumentException|ArithmeticException ex){throw error(422,"POLICY_AMOUNT_INVALID","Use exact currency amounts with maximum greater than minimum.");}
        String category=blank(s.categoryId()),department=blank(s.departmentId());if(category!=null)category(c.tenantId(),category);if(department!=null)department(c.tenantId(),department);
        if(s.validFrom()!=null&&s.validUntil()!=null&&s.validUntil().isBefore(s.validFrom()))throw error(422,"POLICY_DATES_INVALID","The policy end date precedes its start date.");
        validateConditions(c.tenantId(),s.conditions());
        if(s.stages().stream().noneMatch(stage->stage.conditions()==null))throw error(422,"APPROVAL_BASE_STAGE_REQUIRED","Keep at least one unconditional approval stage. Conditional routing cannot automatically approve expenses.");
        List<StageSpec> stages=new ArrayList<>();
        for(var stage:s.stages()){
            validateConditions(c.tenantId(),stage.conditions());
            if(!Set.of("ANY","ALL","QUORUM").contains(stage.voting()))throw error(422,"APPROVAL_VOTING_INVALID","Choose any one, all approvers, or a fixed quorum.");
            if(stage.voting().equals("ANY")&&stage.requiredVotes()!=1)throw error(422,"APPROVAL_VOTING_INVALID","Any-one stages require one vote.");
            var ids=stage.userIds()==null?List.<String>of():stage.userIds();
            if((stage.role()==null)==ids.isEmpty()||new HashSet<>(ids).size()!=ids.size())throw error(422,"APPROVAL_TARGET_INVALID","Each stage needs one role group or distinct named approvers.");
            if(stage.role()!=null&&!Set.of(Role.OWNER,Role.ACCOUNTANT,Role.APPROVER).contains(stage.role()))throw error(422,"APPROVAL_ROLE_INVALID","Select a role with approval authority.");
            var eligible=directory.eligible(c.tenantId(),stage.role(),ids);
            if((!ids.isEmpty()&&eligible.size()!=ids.size())||eligible.size()<(stage.voting().equals("ALL")?1:stage.requiredVotes()))throw error(422,"APPROVAL_QUORUM_UNAVAILABLE","The stage does not have enough active authorized approvers.");
            stages.add(new StageSpec(stage.name().trim(),stage.role(),List.copyOf(ids),stage.voting().equals("ALL")?1:stage.requiredVotes(),stage.conditions(),stage.voting()));
        }
        return new PolicySpec(s.name().trim(),s.priority(),s.currency(),s.minimum(),s.maximum(),category,department,s.validFrom(),s.validUntil(),s.allowDelegation(),s.reminderHours(),s.maxReminders(),List.copyOf(stages),s.conditions());
    }
    public ExpenseCategory category(String tenant,String id){return categories.findByTenantIdAndId(tenant,id).orElseThrow(()->notFound());}
    public ExpenseDepartment department(String tenant,String id){return departments.findByTenantIdAndId(tenant,id).orElseThrow(()->notFound());}
    private CategoryView view(ExpenseCategory c){return new CategoryView(c.getId(),c.getCode(),c.getName(),c.getAccountId(),c.isActive(),c.getVersion());}
    private DepartmentView view(ExpenseDepartment d){return new DepartmentView(d.getId(),d.getCode(),d.getName(),d.isActive(),d.getVersion());}
    private PolicyView view(ApprovalPolicy p){return new PolicyView(p.getId(),p.getFamilyId(),p.getRevision(),p.isActive(),p.getVersion(),definition(p));}
    public static String blank(String text){return text==null||text.isBlank()?null:text;}
    public static PageRequest page(int page,int size){if(page<0||size<1||size>100)throw error(422,"INVALID_PAGE","Use a non-negative page and size between 1 and 100.");return PageRequest.of(page,size);}
    public static void version(long actual,long expected){if(actual!=expected)throw error(409,"STALE_VERSION","This record changed. Reload before continuing.");}
    public static ApiException notFound(){return error(404,"EXPENSE_RESOURCE_NOT_FOUND","The requested expense resource was not found.");}
    public static ApiException error(int code,String name,String text){return new ApiException(HttpStatus.valueOf(code),name,text);}
}

