package com.ledgerpilot.ledgerpilot_backend.configuration.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.*;

@Entity @Table(name="configuration_revisions") @Getter @Setter @NoArgsConstructor
public class ConfigurationRevision extends BaseEntity {
    @Column(nullable=false,length=36,columnDefinition="char(36)") private String tenantId;
    @Column(nullable=false,length=60) private String settingKey;
    @Column(nullable=false,length=20) private String scope;
    @Column(nullable=false,length=36) private String ownerKey;
    @Column(nullable=false) private int revision;
    @Column(nullable=false,length=20) private String state;
    @Column(nullable=false,length=160) private String settingValue;
    @Column(nullable=false,length=500) private String reason;
    @Column(nullable=false) private LocalDate effectiveFrom;
    private LocalDate effectiveUntil;
    @Column(nullable=false,length=36,columnDefinition="char(36)") private String actorId;
    private Instant publishedAt;
    private Instant retiredAt;
}
