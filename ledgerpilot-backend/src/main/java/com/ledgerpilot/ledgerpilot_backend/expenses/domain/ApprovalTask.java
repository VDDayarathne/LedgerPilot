package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Table(name="approval_tasks") @Getter @Setter @NoArgsConstructor
public class ApprovalTask extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String runId;
    @Column(nullable=false,updatable=false) private int stage;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String assigneeId;
    @Column(nullable=false,length=120,updatable=false) private String assigneeName;
    @Column(columnDefinition="char(36)") private String delegateId;
    @Column(length=120) private String delegateName;
    @Enumerated(EnumType.STRING) @Column(length=20,updatable=false) private Role requiredRole;
    @Column(nullable=false,length=24) private String status="PENDING";
    private Instant nextReminderAt;
    @Column(nullable=false,updatable=false) private int reminderHours;
    @Column(nullable=false,updatable=false) private int maxReminders;
    @Column(nullable=false) private int remindersSent;
    public String effectiveAssignee(){return delegateId==null?assigneeId:delegateId;}
}
