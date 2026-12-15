package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Table(name="expense_notifications") @Getter @Setter @NoArgsConstructor
public class ExpenseNotification extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String expenseId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String recipientId;
    @Column(nullable=false,length=1000,updatable=false) private String message;
    @Column(length=32,updatable=false) private String eventType;
    @Column(columnDefinition="char(36)",updatable=false) private String templateRevisionId;
    @Column(nullable=false,length=120,updatable=false) private String dedupeKey;
    private Instant readAt;
}
