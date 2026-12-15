package com.ledgerpilot.ledgerpilot_backend.masterdata.api;

import com.ledgerpilot.ledgerpilot_backend.masterdata.domain.MasterKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;

public final class MasterContracts {
    public record Create(@NotNull MasterKind kind,@NotBlank @Pattern(regexp="[A-Z0-9][A-Z0-9_-]{0,31}") String code,
                         @NotBlank @Size(max=160) String name,@NotNull @Size(max=500) String description,
                         @Size(max=36) String branchId,@Min(0) @Max(3650) Integer paymentDays,LocalDate validFrom,LocalDate validUntil) {}
    public record Update(@NotBlank @Size(max=160) String name,@NotNull @Size(max=500) String description,
                         @Size(max=36) String branchId,@Min(0) @Max(3650) Integer paymentDays,LocalDate validFrom,LocalDate validUntil,
                         boolean active,@Min(0) long version) {}
    public record Import(@NotEmpty @Size(max=100) List<@Valid Create> records) {}
    public record View(String id,MasterKind kind,String code,String name,String description,String branchId,Integer paymentDays,
                       LocalDate validFrom,LocalDate validUntil,boolean active,long version,Instant updatedAt,String scope) {}
    public record History(String id,String actorId,String action,Instant occurredAt,View snapshot) {}
    public record Catalog(List<MasterKind> kinds,boolean canManage,List<View> systemDefaults) {}
}
