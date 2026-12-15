package com.ledgerpilot.ledgerpilot_backend.expenses.application;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.NotificationContracts.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.*;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.regex.Pattern;
import static com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseSettings.error;

@Service @Transactional(readOnly=true)
public class NotificationAutomation {
    private static final Pattern SLOT=Pattern.compile("\\{\\{([a-zA-Z]+)\\}\\}");
    private static final Map<String,Integer> LENGTHS=Map.of("expenseReference",12,"merchant",160,"currency",3,"total",24,"status",30);
    private final NotificationTemplateRepository templates;private final NotificationDispatchRepository dispatches;private final NotificationRepository inbox;private final ExpenseRepository expenses;
    private final TenantAccessService access;private final TenantService tenants;private final ApproverDirectory people;private final ExpenseSettings dimensions;private final ExpenseFieldRules rules;private final AuditService audit;private final ObjectMapper json;
    public NotificationAutomation(NotificationTemplateRepository t,NotificationDispatchRepository d,NotificationRepository n,ExpenseRepository e,TenantAccessService a,TenantService ts,ApproverDirectory p,ExpenseSettings s,ExpenseFieldRules r,AuditService au,ObjectMapper j){templates=t;dispatches=d;inbox=n;expenses=e;access=a;tenants=ts;people=p;dimensions=s;rules=r;audit=au;json=j;}
    public List<Setting> settings(){var c=access.context(Permission.EXPENSE_CONFIGURE);return Arrays.stream(Event.values()).map(e->new Setting(e,e.recipient,new Definition(e,true,e.message,null),current(c.tenantId(),e))).toList();}
    public Page<Template> history(Event event,int page,int size){var c=access.context(Permission.EXPENSE_CONFIGURE);return templates.findByTenantIdAndEventTypeOrderByRevisionDesc(c.tenantId(),event.name(),page(page,size)).map(this::view);}
    public Page<Delivery> deliveries(int page,int size){var c=access.context(Permission.EXPENSE_CONFIGURE);return dispatches.findByTenantIdOrderByCreatedAtDescIdDesc(c.tenantId(),page(page,size)).map(d->new Delivery(d.getId(),d.getExpenseId(),d.getRecipientId(),people.person(c.tenantId(),d.getRecipientId()).map(ApproverDirectory.Person::name).orElse("Inactive recipient"),Event.valueOf(d.getEventType()),d.getTemplateRevisionId(),d.getTemplateRevisionId()==null?0:templates.findByTenantIdAndId(c.tenantId(),d.getTemplateRevisionId()).orElseThrow().getRevision(),d.getOutcome(),d.getCreatedAt()));}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Template publish(Publish input){var c=tenants.lockForOperation(Permission.EXPENSE_CONFIGURE);validate(c.tenantId(),input.definition());var old=current(c.tenantId(),input.definition().event());int revision=old==null?0:old.revision();if(input.expectedRevision()!=revision)throw error(409,"NOTIFICATION_TEMPLATE_STALE","This event's template changed. Reload before publishing.");if(revision>=10000)throw error(422,"NOTIFICATION_TEMPLATE_LIMIT","Template history limit reached.");var t=new NotificationTemplate();t.setTenantId(c.tenantId());t.setEventType(input.definition().event().name());t.setRevision(revision+1);t.setDefinitionJson(json.writeValueAsString(input.definition()));t.setReason(input.reason());t.setActorId(c.actorId());templates.saveAndFlush(t);audit.record(c.tenantId(),c.actorId(),"NOTIFICATION_TEMPLATE_PUBLISHED","NOTIFICATION_TEMPLATE",t.getId(),"event="+t.getEventType()+";revision="+t.getRevision());return view(t);}
    public PreviewResult preview(Preview input){var c=access.context(Permission.EXPENSE_CONFIGURE);validate(c.tenantId(),input.definition());var e=expenses.findByTenantIdAndId(c.tenantId(),input.expenseId()).orElseThrow(()->error(404,"EXPENSE_NOT_FOUND","Expense not found."));var d=input.definition();boolean matches=matches(d,e);return new PreviewResult(render(d.body(),e),d.enabled(),matches,d.enabled()&&matches,d.event().recipient,"Preview only; no notification or workflow action is created. Actual delivery also requires a real workflow event and an eligible recipient.");}
    /** Internal event port: caller owns the tenant operation lock and source transaction. */
    @Transactional(propagation=Propagation.MANDATORY)
    public void emit(ExpenseRecord e,String recipient,Event event,String key){
        if(dispatches.existsByTenantIdAndDedupeKey(e.getTenantId(),key)||inbox.existsByTenantIdAndDedupeKey(e.getTenantId(),key))return;
        var template=current(e.getTenantId(),event);var d=template==null?new Definition(event,true,event.message,null):template.definition();
        var person=people.person(e.getTenantId(),recipient);boolean own=e.getSubmitterId().equals(recipient);
        boolean eligible=person.isPresent()&&person.get().role().permissions().contains(Permission.EXPENSE_READ)&&(own||person.get().role().permissions().contains(Permission.EXPENSE_READ_ALL));
        if(Set.of(Event.ASSIGNED,Event.DELEGATED,Event.REMINDER).contains(event))eligible=eligible&&!own&&person.get().role().permissions().contains(Permission.EXPENSE_APPROVE);
        String outcome=!eligible?"RECIPIENT_INELIGIBLE":!d.enabled()?"DISABLED":!matches(d,e)?"CONDITION_NOT_MET":"DELIVERED";
        var dispatch=new NotificationDispatch();dispatch.setTenantId(e.getTenantId());dispatch.setExpenseId(e.getId());dispatch.setRecipientId(recipient);dispatch.setEventType(event.name());dispatch.setTemplateRevisionId(template==null?null:template.id());dispatch.setOutcome(outcome);dispatch.setDedupeKey(key);dispatches.save(dispatch);
        if(outcome.equals("DELIVERED")){var n=new ExpenseNotification();n.setTenantId(e.getTenantId());n.setExpenseId(e.getId());n.setRecipientId(recipient);n.setMessage(render(d.body(),e));n.setDedupeKey(key);n.setEventType(event.name());n.setTemplateRevisionId(template==null?null:template.id());inbox.save(n);}
    }
    private Template current(String tenant,Event event){return templates.findFirstByTenantIdAndEventTypeOrderByRevisionDesc(tenant,event.name()).map(this::view).orElse(null);}
    private Template view(NotificationTemplate t){return new Template(t.getId(),t.getRevision(),json.readValue(t.getDefinitionJson(),Definition.class),t.getReason(),t.getCreatedAt());}
    private boolean matches(Definition d,ExpenseRecord e){return rules.matchesConditions(d.conditions(),new FormContracts.Context(e.getCategoryId(),e.getDepartmentId(),e.getCurrency(),e.getTotal().toPlainString()));}
    private void validate(String tenant,Definition d){
        rules.validateConditions(d.conditions());if(d.conditions()!=null)for(var c:d.conditions().conditions()){if(c.fact().equals("categoryId"))dimensions.category(tenant,c.value());if(c.fact().equals("departmentId"))dimensions.department(tenant,c.value());}
        var m=SLOT.matcher(d.body());int max=0;while(m.find()){Integer size=LENGTHS.get(m.group(1));if(size==null)throw error(422,"NOTIFICATION_VARIABLE","Use only expenseReference, merchant, currency, total or status variables.");max+=size;}
        String literal=SLOT.matcher(d.body()).replaceAll("");if(literal.contains("{")||literal.contains("}")||literal.contains("<")||literal.contains(">")||literal.matches("(?s).*[\\p{Cntrl}&&[^\\n\\t]].*"))throw error(422,"NOTIFICATION_TEMPLATE_SYNTAX","Use plain text and supported {{variable}} placeholders; HTML, expressions and control characters are not supported.");
        if(max+literal.length()>1000)throw error(422,"NOTIFICATION_TEMPLATE_LENGTH","The template could exceed 1,000 characters after rendering. Use fewer variables or shorter text.");
    }
    private String render(String body,ExpenseRecord e){var values=Map.of("expenseReference","EXP-"+e.getId().substring(0,8).toUpperCase(Locale.ROOT),"merchant",e.getMerchant(),"currency",e.getCurrency(),"total",e.getTotal().setScale(java.util.Currency.getInstance(e.getCurrency()).getDefaultFractionDigits(),java.math.RoundingMode.UNNECESSARY).toPlainString(),"status",e.getStatus());var m=SLOT.matcher(body);var result=new StringBuilder();while(m.find())m.appendReplacement(result,java.util.regex.Matcher.quoteReplacement(values.get(m.group(1))));m.appendTail(result);return result.toString();}
    private PageRequest page(int p,int s){if(p<0||s<1||s>100)throw error(422,"INVALID_PAGE","Use page size 1–100.");return PageRequest.of(p,s);}
}
