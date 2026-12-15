package com.ledgerpilot.ledgerpilot_backend.expenses.application;
import com.ledgerpilot.ledgerpilot_backend.authorization.Permission;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.Instant;
@Service
public class ReminderDelivery {
    private final TaskRepository tasks;private final RunRepository runs;private final ExpenseRepository expenses;
    private final ApproverDirectory people;private final TenantService tenants;private final NotificationAutomation automation;
    public ReminderDelivery(TaskRepository t,RunRepository r,ExpenseRepository e,ApproverDirectory p,TenantService ts,NotificationAutomation a){tasks=t;runs=r;expenses=e;people=p;tenants=ts;automation=a;}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void send(String tenant,String id){
        boolean active=tenants.lockForBackgroundOperation(tenant);
        var t=tasks.lock(tenant,id).orElse(null);var now=Instant.now();
        if(t==null||!"PENDING".equals(t.getStatus())||t.getNextReminderAt()==null||t.getNextReminderAt().isAfter(now)||t.getRemindersSent()>=t.getMaxReminders())return;
        if(!active){t.setNextReminderAt(now.plusSeconds(t.getReminderHours()*3600L));return;}
        var r=runs.findByTenantIdAndId(tenant,t.getRunId()).orElseThrow();var e=expenses.findByTenantIdAndId(tenant,r.getExpenseId()).orElseThrow();
        if(!"SUBMITTED".equals(r.getStatus())||!"SUBMITTED".equals(e.getStatus())||!r.getId().equals(e.getActiveRunId())||t.getStage()!=r.getCurrentStage()){t.setNextReminderAt(null);return;}
        var recipient=people.person(tenant,t.effectiveAssignee());
        if(recipient.isEmpty()||!recipient.get().role().permissions().contains(Permission.EXPENSE_APPROVE)||(t.getRequiredRole()!=null&&recipient.get().role()!=t.getRequiredRole())||e.getSubmitterId().equals(t.effectiveAssignee())){t.setNextReminderAt(now.plusSeconds(t.getReminderHours()*3600L));return;}
        int next=t.getRemindersSent()+1;automation.emit(e,t.effectiveAssignee(),NotificationContracts.Event.REMINDER,"reminder:"+t.getId()+":"+next);
        // A suppressed reminder consumes one existing policy-bounded opportunity, preventing later replay/flooding.
        t.setRemindersSent(next);t.setNextReminderAt(next>=t.getMaxReminders()?null:now.plusSeconds(t.getReminderHours()*3600L));
    }
}
