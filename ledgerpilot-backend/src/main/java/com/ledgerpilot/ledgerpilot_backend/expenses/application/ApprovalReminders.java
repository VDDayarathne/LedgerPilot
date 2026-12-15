package com.ledgerpilot.ledgerpilot_backend.expenses.application;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.TaskRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import java.time.Instant;
/** Bounded scheduler scan; each candidate commits separately in tenant-first lock order. */
@Service
public class ApprovalReminders {
    private final TaskRepository tasks;private final ReminderDelivery delivery;
    public ApprovalReminders(TaskRepository t,ReminderDelivery d){tasks=t;delivery=d;}
    public void sendDue(){for(var candidate:tasks.due(Instant.now(),PageRequest.of(0,50)))delivery.send(candidate.getTenantId(),candidate.getId());}
}
