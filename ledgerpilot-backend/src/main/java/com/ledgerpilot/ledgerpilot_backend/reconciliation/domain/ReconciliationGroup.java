package com.ledgerpilot.ledgerpilot_backend.reconciliation.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Table(name="reconciliation_groups") @Getter @Setter @NoArgsConstructor
public class ReconciliationGroup extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String bankAccountId;
    @Column(nullable=false,length=64,updatable=false) private String requestKeyHash;
    @Column(nullable=false,length=64,updatable=false) private String requestHash;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String confirmedBy;
    @Column(nullable=false,length=120,updatable=false) private String confirmedName;
    @Column(nullable=false,length=1000,updatable=false) private String reason;
    @Column(nullable=false,length=20) private String status="CONFIRMED";
    @Column(columnDefinition="char(36)") private String unmatchedBy;
    @Column(length=120) private String unmatchedName;
    @Column(length=1000) private String unmatchedReason;
    private Instant unmatchedAt;
}
