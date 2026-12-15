package com.ledgerpilot.ledgerpilot_backend.postings.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="journal_numbering_revisions") @Getter @Setter @NoArgsConstructor
public class NumberingRevision extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,updatable=false) private int revision;
    @Column(nullable=false,length=10,updatable=false) private String prefix;
    @Column(nullable=false,updatable=false) private int padding;
    @Column(nullable=false,length=500,updatable=false) private String reason;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String actorId;
}
