package com.ledgerpilot.ledgerpilot_backend.reconciliation.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.math.BigDecimal;
@Entity @Table(name="bank_transactions") @Getter @Setter @NoArgsConstructor
public class BankTransaction extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String bankAccountId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String importId;
    @Column(nullable=false,updatable=false) private int sourceRow;
    @Column(nullable=false,length=120,updatable=false) private String externalId;
    @Column(nullable=false,length=64,updatable=false) private String externalKey;
    @Column(nullable=false,length=64,updatable=false) private String fingerprint;
    @Column(nullable=false,updatable=false) private LocalDate valueDate;
    @Column(nullable=false,length=500,updatable=false) private String description;
    @Column(nullable=false,length=160,updatable=false) private String reference;
    @Column(nullable=false,columnDefinition="char(3)",updatable=false) private String currency;
    @Column(nullable=false,precision=19,scale=4,updatable=false) private BigDecimal amount;
}
