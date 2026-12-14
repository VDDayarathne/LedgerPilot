package com.ledgerpilot.ledgerpilot_backend.reconciliation.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
@Entity @Table(name="match_allocations") @Getter @Setter @NoArgsConstructor
public class MatchAllocation extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String bankAccountId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String groupId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String transactionId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String journalLineId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String journalId;
    @Column(nullable=false,length=30,updatable=false) private String journalNumber;
    @Column(nullable=false,length=240,updatable=false) private String lineDescription;
    @Column(nullable=false,precision=19,scale=4,updatable=false) private BigDecimal amount;
}
