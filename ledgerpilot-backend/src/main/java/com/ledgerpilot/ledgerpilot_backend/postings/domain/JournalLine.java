package com.ledgerpilot.ledgerpilot_backend.postings.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
@Entity @Table(name="journal_lines") @Getter @Setter @NoArgsConstructor
public class JournalLine extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String journalId;
    @Column(nullable=false,updatable=false) private int position;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String accountId;
    @Column(nullable=false,length=20,updatable=false) private String accountCode;
    @Column(nullable=false,length=160,updatable=false) private String accountName;
    @Column(nullable=false,length=240,updatable=false) private String description;
    @Column(nullable=false,precision=19,scale=4,updatable=false) private BigDecimal debit;
    @Column(nullable=false,precision=19,scale=4,updatable=false) private BigDecimal credit;
}
