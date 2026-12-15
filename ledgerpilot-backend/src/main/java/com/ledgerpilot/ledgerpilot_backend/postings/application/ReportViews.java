package com.ledgerpilot.ledgerpilot_backend.postings.application;
import com.ledgerpilot.ledgerpilot_backend.authorization.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.TenantService;
import com.ledgerpilot.ledgerpilot_backend.audit.application.AuditService;
import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.ReportView;
import com.ledgerpilot.ledgerpilot_backend.postings.persistence.ReportViewRepository;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;

/** Presentation preferences only: no cached totals, SQL, expressions or financial mutations. */
@Service @Transactional(readOnly=true)
public class ReportViews {
    public enum Kind {DASHBOARD,REPORT}
    public record Spec(@NotBlank @Size(max=100) String name,@NotNull Kind kind,
        @NotBlank @Pattern(regexp="[0-9]{4}-[0-9]{2}") String endMonth,boolean rolling,
        @NotBlank @Pattern(regexp="line|area|stacked") String chart,@NotEmpty @Size(max=5) List<@NotBlank String> widgets){}
    public record Command(@NotNull @jakarta.validation.Valid Spec definition,@PositiveOrZero @NotNull Long version){}
    public record View(String id,Spec definition,long version){}
    public record Period(String label,String from,String to,JournalContracts.TrialBalance balance){}
    public record Activity(String endMonth,JournalContracts.TrialBalance balance,List<Period> months){}
    private final ReportViewRepository views;private final TenantAccessService access;private final TenantService tenants;private final AuditService audit;private final JournalService journals;
    public ReportViews(ReportViewRepository v,TenantAccessService a,TenantService t,AuditService au,JournalService j){views=v;access=a;tenants=t;audit=au;journals=j;}
    public List<View> list(){var c=access.context(Permission.JOURNAL_READ);return views.findByTenantIdAndOwnerIdOrderByCreatedAtAscIdAsc(c.tenantId(),c.actorId()).stream().map(this::view).toList();}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View create(Spec d){var c=tenants.lockForOperation(Permission.JOURNAL_READ);validate(d);var all=views.findByTenantIdAndOwnerIdOrderByCreatedAtAscIdAsc(c.tenantId(),c.actorId());if(all.size()>=51)throw error(422,"REPORT_VIEW_LIMIT","Keep at most 50 saved reports and one dashboard.");if(d.kind()==Kind.DASHBOARD&&all.stream().anyMatch(v->v.getKind().equals("DASHBOARD")))throw error(409,"DASHBOARD_EXISTS","Reload your existing dashboard before saving.");if(d.kind()==Kind.REPORT&&all.stream().filter(v->v.getKind().equals("REPORT")).count()>=50)throw error(422,"REPORT_VIEW_LIMIT","Keep at most 50 saved reports.");var v=new ReportView();v.setTenantId(c.tenantId());v.setOwnerId(c.actorId());v.setKind(d.kind().name());apply(v,d);views.saveAndFlush(v);audit.record(c.tenantId(),c.actorId(),"REPORT_VIEW_CREATED","REPORT_VIEW",v.getId(),"kind="+v.getKind());return view(v);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public View update(String id,Command input){var c=tenants.lockForOperation(Permission.JOURNAL_READ);var v=find(c.tenantId(),c.actorId(),id);validate(input.definition());version(v,input.version());if(!v.getKind().equals(input.definition().kind().name()))throw error(422,"REPORT_VIEW_KIND","A saved view cannot change kind.");apply(v,input.definition());views.flush();audit.record(c.tenantId(),c.actorId(),"REPORT_VIEW_UPDATED","REPORT_VIEW",id,"kind="+v.getKind());return view(v);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void delete(String id,long version){var c=tenants.lockForOperation(Permission.JOURNAL_READ);var v=find(c.tenantId(),c.actorId(),id);version(v,version);views.delete(v);audit.record(c.tenantId(),c.actorId(),"REPORT_VIEW_DELETED","REPORT_VIEW",id,"kind="+v.getKind());}
    // One repeatable-read snapshot across totals and all monthly queries, including concurrent posting.
    @Transactional(isolation=Isolation.REPEATABLE_READ)
    public Activity activity(String end){access.context(Permission.JOURNAL_READ);var month=month(end);var periods=new ArrayList<Period>();for(int i=5;i>=0;i--){var m=month.minusMonths(i);var from=m.atDay(1);var to=m.atEndOfMonth();periods.add(new Period(m.toString(),from.toString(),to.toString(),journals.trialBalance(from,to)));}return new Activity(end,journals.trialBalance(month.minusMonths(5).atDay(1),month.atEndOfMonth()),periods);}
    private YearMonth month(String end){try{if(end==null||!end.matches("[0-9]{4}-[0-9]{2}"))throw new IllegalArgumentException();var m=YearMonth.parse(end);if(m.getYear()<2000||m.getYear()>9998)throw new IllegalArgumentException();return m;}catch(Exception ex){throw error(422,"REPORT_MONTH","Choose an ending month between 2000-01 and 9998-12.");}}
    private void validate(Spec d){month(d.endMonth());if(d.name().trim().isEmpty()||d.widgets().stream().anyMatch(w->!Set.of("metrics","trend","allocation","largest","accounts").contains(w))||new HashSet<>(d.widgets()).size()!=d.widgets().size())throw error(422,"REPORT_VIEW_INVALID","Choose a name and unique supported widgets.");}
    private void apply(ReportView v,Spec d){v.setName(d.name().trim());v.setEndMonth(d.endMonth());v.setRolling(d.rolling());v.setChart(d.chart());v.setWidgets(String.join(",",d.widgets()));}
    private void version(ReportView v,long version){if(v.getVersion()!=version)throw error(409,"REPORT_VIEW_STALE","This view changed. Reload saved views before saving again.");}
    private ReportView find(String tenant,String owner,String id){return views.findByTenantIdAndOwnerIdAndId(tenant,owner,id).orElseThrow(()->error(404,"REPORT_VIEW_NOT_FOUND","Saved view not found."));}
    private View view(ReportView v){return new View(v.getId(),new Spec(v.getName(),Kind.valueOf(v.getKind()),v.getEndMonth(),v.isRolling(),v.getChart(),List.of(v.getWidgets().split(","))),v.getVersion());}
    private ApiException error(int status,String code,String message){return new ApiException(HttpStatus.valueOf(status),code,message);}
}
