package com.ledgerpilot.ledgerpilot_backend.postings.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="journal_sequences") @Getter @Setter @NoArgsConstructor
public class JournalSequence extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false) private long lastNumber;
}
