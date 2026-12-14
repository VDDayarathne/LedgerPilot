package com.ledgerpilot.ledgerpilot_backend.reconciliation.application;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;
public final class BankContracts {
    private BankContracts(){}
    public record CreateAccount(@NotBlank @Size(max=120)String name,@Pattern(regexp="[0-9]{4}")String lastFour,@NotBlank @Pattern(regexp="[A-Z]{3}")String currency,@NotBlank @Size(max=36)String ledgerAccountId){}
    public record AccountState(@NotBlank @Size(max=120)String name,@NotNull Boolean active,@NotNull @PositiveOrZero Long version){}
    public record AccountView(String id,String name,String maskedIdentifier,String currency,String ledgerAccountId,String ledgerCode,boolean active,long version){}
    public record Configuration(String baseCurrency,boolean canManage,boolean canReconcile){}
    public record SourceRow(int row,String transactionId,LocalDate date,String description,String reference,String amount,String currency,String externalKey,String fingerprint){}
    public record PreviewRow(SourceRow source,String status,String existingTransactionId,String explanation,String transactionId){}
    public record ImportView(String id,String filename,String sha256,String status,int rows,int inserted,int duplicates,String committedBy,Instant committedAt,long version,Instant createdAt){}
    public record ImportDetail(ImportView bankImport,AccountView account,String previewHash,List<PreviewRow> rows,int newRows,int duplicateRows,int possibleDuplicateRows,int conflictRows,String commitReason){}
    public record Commit(@NotNull @PositiveOrZero Long version,@NotNull @PositiveOrZero Long bankVersion,@NotBlank @Pattern(regexp="[a-f0-9]{64}")String previewHash,
        @NotNull @Size(max=1000)List<@NotNull @Min(2)Integer> acknowledgedRows,@NotBlank @Size(max=1000)String reason){}
    public record TransactionView(String id,String externalId,String importId,int sourceRow,LocalDate date,String description,String reference,String currency,String amount,String matched,String remaining,String status){}
    public record LedgerLine(String id,String journalId,String journalNumber,LocalDate date,String kind,String description,String currency,String amount,String matched,String remaining,String status){}
    public record Suggestions(TransactionView transaction,List<Candidate> candidates,boolean moreAvailable,int windowDays,String explanation){}
    public record Candidate(LedgerLine line,String explanation,boolean exactRemainingAmount,long daysApart){}
    public record Allocation(@NotBlank @Size(max=36)String transactionId,@NotBlank @Size(max=36)String journalLineId,@NotBlank @Pattern(regexp="(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?")String amount){}
    public record Confirm(@NotNull @PositiveOrZero Long bankVersion,@NotEmpty @Size(max=100)List<@NotNull @Valid Allocation> allocations,@NotBlank @Size(max=1000)String reason){}
    public record Unmatch(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=1000)String reason){}
    public record AllocationView(String id,String transactionId,String externalId,String journalLineId,String journalId,String journalNumber,String description,String amount){}
    public record GroupView(String id,String bankAccountId,String currency,String status,String confirmedBy,String confirmedName,String reason,Instant confirmedAt,String unmatchedName,String unmatchedReason,Instant unmatchedAt,List<AllocationView> allocations,long version){}
    public record History(String id,String actorName,String action,String reason,Instant createdAt,GroupView snapshot){}
    public record GroupDetail(GroupView group,List<History> history){}
    public record Summary(String currency,long transactions,long unmatched,long partial,long reconciled,String incoming,String outgoing,String matchedIncoming,String matchedOutgoing,String remainingIncoming,String remainingOutgoing){}
}
