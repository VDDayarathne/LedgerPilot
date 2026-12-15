package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="expense_forms") @Getter @Setter @NoArgsConstructor
public class ExpenseForm extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,updatable=false) private int revision;
    @Column(nullable=false,length=20) private String state="DRAFT";
    @Column(nullable=false,columnDefinition="longtext",updatable=false) private String definitionJson;
    @Column(nullable=false,length=500,updatable=false) private String reason;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String actorId;
    private Instant publishedAt;
}
