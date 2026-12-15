package com.ledgerpilot.ledgerpilot_backend.expenses.application;

import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.ApproverDirectory.Person;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import tools.jackson.databind.JsonNode;
import java.time.*;
import java.util.*;

public final class ExpenseContracts {
    private ExpenseContracts(){}
    public record CategoryCommand(@NotBlank @Pattern(regexp="[A-Z0-9][A-Z0-9_-]{0,19}")String code,@NotBlank @Size(max=120)String name,@NotBlank @Size(max=36)String accountId){}
    public record DepartmentCommand(@NotBlank @Pattern(regexp="[A-Z0-9][A-Z0-9_-]{0,19}")String code,@NotBlank @Size(max=120)String name){}
    public record SettingState(@NotBlank @Size(max=120)String name,@NotNull Boolean active,@NotNull @PositiveOrZero Long version){}
    public record CategoryView(String id,String code,String name,String accountId,boolean active,long version){}
    public record DepartmentView(String id,String code,String name,boolean active,long version){}
    public record Configuration(List<CategoryView> categories,List<DepartmentView> departments,List<Person> approvers,boolean canCreate,boolean canApprove,boolean canConfigure,List<Person> submitters){}
    public record StageSpec(@NotBlank @Size(max=100)String name,Role role,@Size(max=20)List<@NotBlank @Size(max=36)String> userIds,@Min(1) @Max(20)int requiredVotes,@Valid FormContracts.Conditions conditions,@Size(max=10)String voting){
        public StageSpec {voting=voting==null?"QUORUM":voting;}
    }
    public record PolicySpec(@NotBlank @Size(max=120)String name,@Min(0) @Max(10000)int priority,
            @NotBlank @Pattern(regexp="[A-Z]{3}")String currency,
            @NotBlank @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?")String minimum,
            @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?")String maximum,
            @Size(max=36)String categoryId,@Size(max=36)String departmentId,LocalDate validFrom,LocalDate validUntil,
            boolean allowDelegation,@Min(1) @Max(720)int reminderHours,@Min(0) @Max(10)int maxReminders,
            @NotEmpty @Size(max=5)List<@NotNull @Valid StageSpec> stages,@Valid FormContracts.Conditions conditions){}
    public record PolicyCommand(@NotNull @Valid PolicySpec definition,@Size(max=36)String replacesId,@PositiveOrZero Long expectedVersion){}
    public record PolicyState(@NotNull Boolean active,@NotNull @PositiveOrZero Long version){}
    public record PolicyView(String id,String familyId,int revision,boolean active,long version,PolicySpec definition){}
    public record Line(@NotBlank @Size(max=240)String description,
            @NotBlank @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?")String net,
            @NotBlank @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?")String tax){}
    public record DraftFields(@NotBlank @Size(max=1000)String description,@NotBlank @Size(max=36)String categoryId,
            @Size(max=36)String departmentId,@Size(max=100)String project,@NotEmpty @Size(max=50)List<@NotNull @Valid Line> lines,
            @Size(max=36)String formRevisionId,@Size(max=30)Map<@Pattern(regexp="[a-z][a-z0-9_]{0,39}") String,@NotNull @Size(max=1000) String> customValues){
        public DraftFields {customValues=customValues==null?Map.of():Collections.unmodifiableMap(new LinkedHashMap<>(customValues));}
    }
    public record CreateExpense(@NotBlank @Size(max=36)String documentId,@NotNull @Valid DraftFields fields){}
    public record UpdateExpense(@NotNull @Valid DraftFields fields,@NotNull @PositiveOrZero Long version){}
    public record Action(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=1000)String comment){}
    public enum Decision {APPROVE,REJECT,REQUEST_INFO}
    public record VoteCommand(@NotNull Decision decision,@NotBlank @Size(max=36)String taskId,
            @NotNull @PositiveOrZero Long version,@NotBlank @Size(max=1000)String comment){}
    public record DelegateCommand(@NotBlank @Size(max=36)String taskId,@Size(max=36)String targetUserId,
            @NotNull @PositiveOrZero Long version,@NotBlank @Size(max=1000)String comment){}
    public record ExpenseView(String id,String reference,String submitterId,String submitterName,String documentId,String reviewId,
            String merchant,LocalDate date,String currency,String subtotal,String tax,String total,String description,String project,
            String categoryId,String categoryName,String departmentId,String departmentName,List<Line> lines,String status,int submissions,
            String activeRunId,boolean duplicateActiveClaim,boolean canEdit,boolean canSubmit,boolean canCancel,long version,Instant createdAt,FormContracts.Evidence customForm){}
    public record Snapshot(String expenseId,String documentId,String reviewId,String sourceHash,String submitterId,String merchant,
            LocalDate date,String currency,String subtotal,String tax,String total,String description,String project,String categoryId,
            String categoryCode,String categoryName,String accountId,String departmentId,String departmentName,List<Line> lines,FormContracts.Evidence customForm){}
    public record TaskView(String id,int stage,String assigneeId,String assigneeName,String delegateId,String delegateName,Role requiredRole,String status,boolean canVote,boolean canDelegate,int remindersSent){}
    public record VoteView(String id,String taskId,int stage,String actorId,String actorName,String decision,String comment,Instant createdAt){}
    public record RunView(String id,int number,String policyId,String status,int currentStage,PolicySpec policy,JsonNode snapshot,List<TaskView> tasks,List<VoteView> votes,WorkflowContracts.Preview routing){}
    public record HistoryView(String id,String actorId,String actorName,String action,String comment,JsonNode snapshot,Instant createdAt){}
    public record Detail(ExpenseView expense,List<RunView> runs,List<HistoryView> history){}
    public record ApprovalItem(String taskId,String expenseId,String reference,String merchant,String submitterName,String currency,String total,int stage,String stageName,Instant assignedAt){}
    public record NotificationView(String id,String expenseId,String message,boolean read,Instant createdAt,String eventType,String templateRevisionId){}
    public record Totals(String currency,String draft,String submitted,String approved){}
    public record Summary(Map<String,Long> counts,List<Totals> totals,long unreadNotifications){}
}
