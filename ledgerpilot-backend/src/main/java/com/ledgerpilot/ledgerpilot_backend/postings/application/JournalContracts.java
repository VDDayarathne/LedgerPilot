package com.ledgerpilot.ledgerpilot_backend.postings.application;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import tools.jackson.databind.JsonNode;
import java.time.*;
import java.util.List;
public final class JournalContracts {
    private JournalContracts(){}
    public enum TaxTreatment {EXPENSE,RECOVERABLE}
    public record Draft(@NotNull LocalDate accountingDate,@NotBlank @Size(max=36)String offsetAccountId,@NotNull TaxTreatment taxTreatment,
        @Size(max=36)String taxCodeId,@NotEmpty @Size(max=50)List<@NotBlank @Size(max=36)String> lineAccountIds,@NotBlank @Size(max=1000)String reason,@Size(max=36)String mappingRuleId,@PositiveOrZero Long mappingRuleVersion){}
    public record Create(@NotBlank @Size(max=36)String expenseId,@NotNull @Valid Draft draft,@Size(max=36)String replacesId){}
    public record Edit(@NotNull @Valid Draft draft,@NotNull @PositiveOrZero Long version){}
    public record Action(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=1000)String comment){}
    public record Reversal(@NotNull LocalDate accountingDate,@NotBlank @Size(max=1000)String reason,@NotNull @PositiveOrZero Long version){}
    public record Line(String accountId,String accountCode,String accountName,String description,String debit,String credit){}
    public record View(String id,String reference,String number,String expenseId,String approvedRunId,int generation,String kind,String reversesId,String replacesId,
        String reversalId,String reversalStatus,String submitterId,String currency,LocalDate accountingDate,String description,String reason,String taxTreatment,String taxCodeId,
        String offsetAccountId,List<String> lineAccountIds,String status,List<Line> lines,String debitTotal,String creditTotal,String preparedBy,String postedBy,Instant postedAt,
        boolean canEdit,boolean canRequestReview,boolean canPost,boolean canReject,boolean canReopen,boolean canReverse,long version,FinancialContracts.Rule mappingRule,FinancialContracts.Allocation numbering){}
    public record History(String id,String actorName,String action,String comment,Instant createdAt,JsonNode snapshot){}
    public record Detail(View journal,JsonNode approvedSource,List<History> history){}
    public record Configuration(String baseCurrency,boolean canManage,boolean canPost){}
    public record Balance(String accountId,String accountCode,String debit,String credit,String debitBalance,String creditBalance){}
    public record TrialBalance(String currency,LocalDate fromDate,LocalDate toDate,List<Balance> accounts,String debitTotal,String creditTotal,String netDebitTotal,String netCreditTotal,boolean balanced){}
}
