package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ApprovalTask;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.*;
public interface TaskRepository extends JpaRepository<ApprovalTask,String>{
    List<ApprovalTask> findAllByTenantIdAndRunIdOrderByStageAscAssigneeNameAsc(String tenant,String run);
    Optional<ApprovalTask> findByTenantIdAndRunIdAndId(String tenant,String run,String id);
    @Query("select t from ApprovalTask t,ApprovalRun r,ExpenseRecord e where t.tenantId=:tenant and r.tenantId=t.tenantId and r.id=t.runId and e.tenantId=r.tenantId and e.id=r.expenseId and e.activeRunId=r.id and e.status='SUBMITTED' and r.status='SUBMITTED' and t.stage=r.currentStage and t.status='PENDING' and ((t.delegateId is null and t.assigneeId=:actor) or t.delegateId=:actor) order by t.createdAt,t.id")
    Page<ApprovalTask> inbox(String tenant,String actor,Pageable page);
    interface DueTask { String getId();String getTenantId(); }
    @Query("select t.id as id,t.tenantId as tenantId from ApprovalTask t where t.status='PENDING' and t.nextReminderAt<=:now and t.remindersSent<t.maxReminders order by t.nextReminderAt,t.id")
    List<DueTask> due(Instant now,Pageable page);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select t from ApprovalTask t where t.tenantId=:tenant and t.id=:id")
    Optional<ApprovalTask> lock(String tenant,String id);
}
