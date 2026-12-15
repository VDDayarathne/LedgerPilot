package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="approval_runs") @Getter @Setter @NoArgsConstructor
public class ApprovalRun extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String expenseId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String policyId;
    @Column(nullable=false,updatable=false) private int number;
    @Column(nullable=false,columnDefinition="longtext",updatable=false) private String policyJson;
    @Column(nullable=false,columnDefinition="longtext",updatable=false) private String snapshotJson;
    @Column(columnDefinition="longtext",updatable=false) private String routingJson;
    @Column(nullable=false,length=30) private String status="SUBMITTED";
    @Column(nullable=false) private int currentStage=1;
}
