package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="notification_dispatches") @Getter @Setter
public class NotificationDispatch extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String expenseId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String recipientId;
    @Column(nullable=false,length=32,updatable=false) private String eventType;
    @Column(columnDefinition="char(36)",updatable=false) private String templateRevisionId;
    @Column(nullable=false,length=32,updatable=false) private String outcome;
    @Column(nullable=false,length=120,updatable=false) private String dedupeKey;
}
