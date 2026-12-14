package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="expense_events") @Getter @Setter @NoArgsConstructor
public class ExpenseEvent extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String expenseId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String actorId;
    @Column(nullable=false,length=120,updatable=false) private String actorName;
    @Column(nullable=false,length=40,updatable=false) private String action;
    @Column(nullable=false,length=1000,updatable=false) private String comment;
    @Column(nullable=false,columnDefinition="longtext",updatable=false) private String snapshotJson;
}
