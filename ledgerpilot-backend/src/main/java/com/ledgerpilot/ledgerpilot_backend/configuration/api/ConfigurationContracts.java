package com.ledgerpilot.ledgerpilot_backend.configuration.api;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;

public final class ConfigurationContracts {
    public record Draft(@NotBlank @Size(max=60) String key,@NotBlank String scope,@NotBlank @Size(max=160) String value,
                        @NotBlank @Size(max=500) String reason,@NotNull LocalDate effectiveFrom,LocalDate effectiveUntil) {}
    public record Transition(@Min(0) long version) {}
    public record Definition(String key,String label,String description,String defaultValue,List<String> choices,List<String> scopes) {}
    public record Catalog(boolean canManage,List<Definition> definitions) {}
    public record View(String id,String key,String scope,int revision,String state,String value,String reason,LocalDate effectiveFrom,
                       LocalDate effectiveUntil,String actorId,Instant createdAt,Instant publishedAt,Instant retiredAt,long version) {}
    public record Resolved(String key,String value,String source,String revisionId,Integer revision) {}
    public record Validation(boolean valid,String value,List<String> messages) {}
}
