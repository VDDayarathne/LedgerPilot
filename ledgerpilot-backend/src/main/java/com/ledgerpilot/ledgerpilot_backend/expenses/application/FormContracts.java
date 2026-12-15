package com.ledgerpilot.ledgerpilot_backend.expenses.application;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;

/** Controlled custom metadata only: core accounting values remain relational and immutable. */
public final class FormContracts {
    public record Condition(@NotBlank String fact,@NotBlank String operator,@NotNull @Size(max=100) String value) {}
    public record Conditions(@NotBlank String mode,@NotEmpty @Size(max=10) List<@NotNull @Valid Condition> conditions) {}
    public record Field(@NotBlank @Pattern(regexp="[a-z][a-z0-9_]{0,39}") String key,@NotBlank @Size(max=100) String label,
                        @NotNull @Size(max=300) String description,@NotBlank String type,boolean required,
                        @Size(max=30) List<@NotBlank @Size(max=100) String> options,
                        @Min(1) @Max(1000) Integer maxLength,@Size(max=30) String minimum,@Size(max=30) String maximum,
                        @Valid Conditions visibleWhen,@Valid Conditions requiredWhen) {}
    public record Definition(@NotBlank @Size(max=120) String name,@NotNull @Size(max=30) List<@NotNull @Valid Field> fields) {}
    public record Draft(@NotNull @Valid Definition definition,@NotBlank @Size(max=500) String reason) {}
    public record Transition(@NotNull @PositiveOrZero Long version) {}
    public record View(String id,int revision,String state,Definition definition,String reason,String actorId,Instant createdAt,Instant publishedAt,long version) {}
    public record Current(boolean canManage,View form) {}
    public record Context(String categoryId,String departmentId,String currency,String total) {}
    public record Preview(@NotNull @Valid Definition definition,@NotNull Context context,@NotNull @Size(max=30) Map<String,String> values) {}
    public record FieldState(String key,String label,boolean visible,boolean required,String explanation) {}
    public record Evaluation(boolean valid,List<FieldState> fields,Map<String,String> errors) {}
    public record Evidence(String revisionId,int revision,Definition definition,Map<String,String> values,Evaluation validation) {}
}
