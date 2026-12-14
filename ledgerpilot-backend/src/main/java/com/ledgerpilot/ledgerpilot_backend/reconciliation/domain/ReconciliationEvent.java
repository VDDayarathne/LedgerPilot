package com.ledgerpilot.ledgerpilot_backend.reconciliation.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="reconciliation_events") @Getter @Setter @NoArgsConstructor
public class ReconciliationEvent extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String bankAccountId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String groupId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String actorId;
    @Column(nullable=false,length=120,updatable=false) private String actorName;
    @Column(nullable=false,length=30,updatable=false) private String action;
    @Column(nullable=false,length=1000,updatable=false) private String reason;
    @Column(nullable=false,columnDefinition="LONGTEXT",updatable=false) private String snapshotJson;
}
