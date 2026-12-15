package com.ledgerpilot.ledgerpilot_backend.expenses.application;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.FormContracts.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseForm;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.ExpenseFormRepository;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.TenantService;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.*;
import static com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseSettings.error;

@Service @Transactional(readOnly=true)
public class ExpenseForms {
    private final ExpenseFormRepository forms;private final ExpenseFieldRules rules;private final ExpenseSettings settings;private final TenantAccessService access;private final TenantService tenants;private final AuditService audit;private final ObjectMapper json;
    public ExpenseForms(ExpenseFormRepository f,ExpenseFieldRules r,ExpenseSettings s,TenantAccessService a,TenantService t,AuditService au,ObjectMapper j){forms=f;rules=r;settings=s;access=a;tenants=t;audit=au;json=j;}
    public Current current(){var c=access.context(Permission.EXPENSE_READ);return new Current(c.permissions().contains(Permission.EXPENSE_CONFIGURE),current(c.tenantId()));}
    public View current(String tenant){return forms.findFirstByTenantIdAndPublishedAtIsNotNullOrderByRevisionDesc(tenant).filter(f->f.getState().equals("PUBLISHED")).map(this::view).orElse(null);}
    public Page<View> history(int page,int size){var c=access.context(Permission.EXPENSE_CONFIGURE);if(page<0||size<1||size>100)throw error(422,"INVALID_PAGE","Choose a page size from 1 to 100.");return forms.findByTenantIdOrderByRevisionDesc(c.tenantId(),PageRequest.of(page,size)).map(this::view);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View draft(Draft input){var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);validate(c.tenantId(),input.definition());int next=forms.findFirstByTenantIdOrderByRevisionDesc(c.tenantId()).map(f->f.getRevision()+1).orElse(1);if(next>10000)throw error(422,"FORM_LIMIT","Form history limit reached.");var f=new ExpenseForm();f.setTenantId(c.tenantId());f.setRevision(next);f.setDefinitionJson(json.writeValueAsString(input.definition()));f.setReason(input.reason());f.setActorId(c.actorId());forms.saveAndFlush(f);event(c,f,"DRAFTED");return view(f);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View transition(String id,Transition input,boolean publish){var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);var f=find(c.tenantId(),id);if(f.getVersion()!=input.version())throw error(409,"FORM_VERSION","This revision changed. Reload before continuing.");if(publish){if(!f.getState().equals("DRAFT"))throw error(409,"FORM_STATE","Only drafts can publish.");var latest=forms.findFirstByTenantIdAndPublishedAtIsNotNullOrderByRevisionDesc(c.tenantId());if(latest.isPresent()&&latest.get().getRevision()>f.getRevision())throw error(409,"FORM_STALE_DRAFT","A newer form was published. Copy these fields into a new draft.");validate(c.tenantId(),definition(f));f.setState("PUBLISHED");f.setPublishedAt(Instant.now());}else{if(!f.getState().equals("PUBLISHED")||!Objects.equals(forms.findFirstByTenantIdAndPublishedAtIsNotNullOrderByRevisionDesc(c.tenantId()).map(ExpenseForm::getId).orElse(null),id))throw error(409,"FORM_STATE","Only the current published form can be deactivated.");f.setState("RETIRED");}forms.flush();event(c,f,publish?"PUBLISHED":"RETIRED");return view(f);}
    public Evaluation preview(Preview input){var c=access.context(Permission.EXPENSE_CONFIGURE);validate(c.tenantId(),input.definition());if(input.context().total()==null||!input.context().total().matches("(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?"))throw error(422,"RULE_CONTEXT","Use an exact nonnegative preview total.");return rules.evaluate(input.definition(),input.context(),input.values(),true);}
    public Evidence evaluate(String tenant,String revisionId,Map<String,String> values,Context context,boolean submission,boolean requireCurrent){
        var latest=current(tenant);if(requireCurrent&&!Objects.equals(latest==null?null:latest.id(),revisionId))throw error(409,"EXPENSE_FORM_CHANGED","The expense form changed. Review and adopt the current form, then save the draft before submitting.");
        if(revisionId==null){if(!values.isEmpty())throw error(422,"FORM_UNKNOWN_FIELD","There is no custom form for these values.");return null;}
        var f=find(tenant,revisionId);if(f.getPublishedAt()==null)throw error(422,"FORM_UNPUBLISHED","Expense fields must use a published form.");var evaluation=rules.evaluate(definition(f),context,values,submission);return new Evidence(f.getId(),f.getRevision(),definition(f),Map.copyOf(values),evaluation);
    }
    private void validate(String tenant,Definition d){rules.validate(d);for(var f:d.fields())for(var group:Arrays.asList(f.visibleWhen(),f.requiredWhen()))if(group!=null)for(var condition:group.conditions()){if(condition.fact().equals("categoryId"))settings.category(tenant,condition.value());if(condition.fact().equals("departmentId"))settings.department(tenant,condition.value());}}
    private ExpenseForm find(String tenant,String id){return forms.findByTenantIdAndId(tenant,id).orElseThrow(()->error(404,"FORM_NOT_FOUND","Expense form not found."));}
    private Definition definition(ExpenseForm f){return json.readValue(f.getDefinitionJson(),Definition.class);}
    private View view(ExpenseForm f){return new View(f.getId(),f.getRevision(),f.getState(),definition(f),f.getReason(),f.getActorId(),f.getCreatedAt(),f.getPublishedAt(),f.getVersion());}
    private void event(TenantAccessService.Context c,ExpenseForm f,String action){audit.record(c.tenantId(),c.actorId(),"EXPENSE_FORM_"+action,"EXPENSE_FORM",f.getId(),"revision="+f.getRevision());}
}
