package com.ledgerpilot.ledgerpilot_backend.expenses.application;

import com.ledgerpilot.ledgerpilot_backend.authorization.Permission;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseNotification;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.ApproverDirectory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.Instant;

@Service
public class ApprovalReminders {
    private final TaskRepository tasks;private final RunRepository runs;private final ExpenseRepository expenses;
    private final NotificationRepository notifications;private final ApproverDirectory directory;
    public ApprovalReminders(TaskRepository t,RunRepository r,ExpenseRepository e,NotificationRepository n,ApproverDirectory d){tasks=t;runs=r;expenses=e;notifications=n;directory=d;}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void sendDue(){
        for(var candidate:tasks.due(Instant.now(),PageRequest.of(0,50))){
            var t=tasks.lock(candidate.getTenantId(),candidate.getId()).orElseThrow();
            if(!"PENDING".equals(t.getStatus())||t.getNextReminderAt()==null||t.getNextReminderAt().isAfter(Instant.now())||t.getRemindersSent()>=t.getMaxReminders())continue;
            var r=runs.findByTenantIdAndId(t.getTenantId(),t.getRunId()).orElseThrow();var e=expenses.findByTenantIdAndId(t.getTenantId(),r.getExpenseId()).orElseThrow();
            if(!"SUBMITTED".equals(r.getStatus())||!"SUBMITTED".equals(e.getStatus())||!r.getId().equals(e.getActiveRunId())||t.getStage()!=r.getCurrentStage()){t.setNextReminderAt(null);continue;}
            var recipient=directory.person(t.getTenantId(),t.effectiveAssignee());
            if(recipient.isEmpty()||!recipient.get().role().permissions().contains(Permission.EXPENSE_APPROVE)||(t.getRequiredRole()!=null&&recipient.get().role()!=t.getRequiredRole())||e.getSubmitterId().equals(t.effectiveAssignee())){t.setNextReminderAt(Instant.now().plusSeconds(t.getReminderHours()*3600L));continue;}
            int next=t.getRemindersSent()+1;String key="reminder:"+t.getId()+":"+next;
            if(!notifications.existsByTenantIdAndDedupeKey(t.getTenantId(),key)){
                var n=new ExpenseNotification();n.setTenantId(t.getTenantId());n.setExpenseId(e.getId());n.setRecipientId(t.effectiveAssignee());n.setMessage("Reminder: an expense is still waiting for your approval.");n.setDedupeKey(key);notifications.save(n);
            }
            t.setRemindersSent(next);t.setNextReminderAt(next>=t.getMaxReminders()?null:Instant.now().plusSeconds(t.getReminderHours()*3600L));
        }
    }
}
