package com.ledgerpilot.ledgerpilot_backend.expenses.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
@Entity @Table(name="expenses") @Getter @Setter @NoArgsConstructor
public class ExpenseRecord extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String submitterId;
    @Column(nullable=false,length=120,updatable=false) private String submitterName;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String documentId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String reviewId;
    @Column(nullable=false,columnDefinition="char(64)",updatable=false) private String sourceHash;
    @Column(nullable=false,length=160,updatable=false) private String merchant;
    @Column(nullable=false,updatable=false) private LocalDate expenseDate;
    @Column(nullable=false,columnDefinition="char(3)",updatable=false) private String currency;
    @Column(nullable=false,precision=19,scale=4,updatable=false) private BigDecimal subtotal;
    @Column(nullable=false,precision=19,scale=4,updatable=false) private BigDecimal tax;
    @Column(nullable=false,precision=19,scale=4,updatable=false) private BigDecimal total;
    @Column(nullable=false,length=1000) private String description;
    @Column(length=100) private String project;
    @Column(nullable=false,columnDefinition="char(36)") private String categoryId;
    @Column(columnDefinition="char(36)") private String departmentId;
    @Column(nullable=false,columnDefinition="longtext") private String linesJson;
    @Column(columnDefinition="char(36)") private String formRevisionId;
    @Column(columnDefinition="longtext") private String customValuesJson;
    @Column(nullable=false,length=30) private String status="DRAFT";
    @Column(columnDefinition="char(36)") private String activeRunId;
    @Column(nullable=false) private int submissions;
    @Column(nullable=false) private long activitySequence;
}
