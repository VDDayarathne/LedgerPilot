package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="approval_policies") @Getter @Setter @NoArgsConstructor
public class ApprovalPolicy extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String familyId;
    @Column(nullable=false,updatable=false) private int revision;
    @Column(nullable=false,length=120,updatable=false) private String name;
    @Column(nullable=false,updatable=false) private int priority;
    @Column(nullable=false,columnDefinition="char(3)",updatable=false) private String currency;
    @Column(nullable=false,columnDefinition="longtext",updatable=false) private String definitionJson;
    @Column(nullable=false) private boolean active=true;
}
