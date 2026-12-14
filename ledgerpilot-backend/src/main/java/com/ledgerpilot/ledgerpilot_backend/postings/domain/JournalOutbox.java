package com.ledgerpilot.ledgerpilot_backend.postings.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="journal_outbox") @Getter @Setter @NoArgsConstructor
public class JournalOutbox extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String journalId;
    @Column(nullable=false,length=30,updatable=false) private String eventType="JOURNAL_POSTED";
    @Column(nullable=false,columnDefinition="LONGTEXT",updatable=false) private String payloadJson;
    @Column(nullable=false,length=20) private String status="PENDING";
}
