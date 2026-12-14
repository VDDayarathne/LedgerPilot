package com.ledgerpilot.ledgerpilot_backend.expenses.application;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component @ConditionalOnProperty(name="app.expenses.reminders-enabled",havingValue="true",matchIfMissing=true)
public class ExpenseReminderSchedule {
    private final ApprovalReminders reminders;
    public ExpenseReminderSchedule(ApprovalReminders r){reminders=r;}
    @Scheduled(fixedDelayString="${app.expenses.reminder-poll-ms:60000}") public void poll(){reminders.sendDue();}
}
