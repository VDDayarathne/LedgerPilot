package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="notification_templates") @Getter @Setter
public class NotificationTemplate extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,length=32,updatable=false) private String eventType;
    @Column(nullable=false,updatable=false) private int revision;
    @Column(nullable=false,columnDefinition="longtext",updatable=false) private String definitionJson;
    @Column(nullable=false,length=500,updatable=false) private String reason;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String actorId;
}
