package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="approval_votes") @Getter @Setter @NoArgsConstructor
public class ApprovalVote extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String runId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String taskId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String actorId;
    @Column(nullable=false,length=120,updatable=false) private String actorName;
    @Column(nullable=false,updatable=false) private int stage;
    @Column(nullable=false,length=24,updatable=false) private String decision;
    @Column(nullable=false,length=1000,updatable=false) private String comment;
}
