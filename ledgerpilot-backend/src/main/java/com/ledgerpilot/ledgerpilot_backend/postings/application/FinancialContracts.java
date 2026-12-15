package com.ledgerpilot.ledgerpilot_backend.postings.application;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;

public final class FinancialContracts {
    public record NumberingCommand(@NotBlank @Pattern(regexp="[A-Z][A-Z0-9_-]{0,9}")String prefix,@Min(1) @Max(12)int padding,@Min(0)int expectedRevision,@NotBlank @Size(max=500)String reason) {}
    public record Numbering(String id,int revision,String prefix,int padding,String reason,String actorId,Instant createdAt) {}
    public record Status(boolean canManage,Numbering numbering,String lastCounter,String nextNumber) {}
    public record Allocation(String number,Numbering configuration,String counter) {}
    public record RuleSpec(@NotBlank @Size(max=120)String name,@Min(0) @Max(10000)int priority,@NotBlank @Pattern(regexp="[A-Z]{3}")String currency,
                           @Size(max=36)String categoryId,@Size(max=36)String departmentId,LocalDate validFrom,LocalDate validUntil,
                           @NotBlank @Size(max=36)String debitAccountId,@NotBlank @Size(max=36)String offsetAccountId,
                           @NotNull JournalContracts.TaxTreatment taxTreatment,@Size(max=36)String taxCodeId) {}
    public record PublishRule(@NotNull @Valid RuleSpec definition,@Size(max=36)String replacesId,@PositiveOrZero Long expectedVersion,@NotBlank @Size(max=500)String reason) {}
    public record RuleState(@NotNull Boolean active,@NotNull @PositiveOrZero Long version) {}
    public record Rule(String id,String familyId,int revision,boolean active,long version,RuleSpec definition,String reason,String actorId,Instant createdAt) {}
    public record MappingPreview(Rule rule,JournalContracts.Draft draft,String message) {}
}
