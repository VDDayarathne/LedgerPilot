package com.ledgerpilot.ledgerpilot_backend.expenses.application;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseContracts.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.application.ApproverDirectory.Person;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

public final class WorkflowContracts {
    public record Context(@NotBlank @Size(max=36)String categoryId,@Size(max=36)String departmentId,
                          @NotBlank @Pattern(regexp="[A-Z]{3}")String currency,
                          @NotBlank @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?")String total,
                          @NotBlank @Size(max=36)String submitterId) {}
    public record PreviewCommand(@NotNull @Valid Context context,@Valid PolicyCommand candidate) {}
    public record Match(String id,int revision,String name,int priority,boolean matches,List<String> reasons) {}
    public record Stage(int sourceStage,Integer executionStage,String name,boolean included,String voting,int requiredVotes,List<Person> approvers,String explanation) {}
    public record Preview(boolean ready,String code,String message,String policyId,Integer revision,PolicySpec policy,PolicySpec execution,
                          List<Match> matches,List<Stage> stages,LocalDate evaluatedOn,String submitterId) {}
}
