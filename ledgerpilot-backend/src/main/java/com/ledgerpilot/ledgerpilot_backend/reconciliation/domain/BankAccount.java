package com.ledgerpilot.ledgerpilot_backend.reconciliation.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="bank_accounts") @Getter @Setter @NoArgsConstructor
public class BankAccount extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,length=120) private String name;
    @Column(length=4,updatable=false) private String lastFour;
    @Column(nullable=false,columnDefinition="char(3)",updatable=false) private String currency;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String ledgerAccountId;
    @Column(nullable=false,length=20,updatable=false) private String ledgerCode;
    @Column(nullable=false) private boolean active=true;
    @Column(nullable=false) private long activitySequence;
}
