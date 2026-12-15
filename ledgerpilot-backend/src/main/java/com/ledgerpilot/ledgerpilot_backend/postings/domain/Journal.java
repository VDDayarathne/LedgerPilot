package com.ledgerpilot.ledgerpilot_backend.postings.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.*;
@Entity @Table(name="journals") @Getter @Setter @NoArgsConstructor
public class Journal extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String expenseId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String approvedRunId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String submitterId;
    @Column(nullable=false,updatable=false) private int generation;
    @Column(nullable=false,length=20,updatable=false) private String kind="EXPENSE";
    @Column(columnDefinition="char(36)",updatable=false) private String reversesId;
    @Column(columnDefinition="char(36)",updatable=false) private String replacesId;
    @Column(nullable=false,columnDefinition="LONGTEXT",updatable=false) private String sourceJson;
    @Column(nullable=false,columnDefinition="char(3)",updatable=false) private String currency;
    @Column(nullable=false) private LocalDate accountingDate;
    @Column(nullable=false,length=1000) private String description;
    @Column(nullable=false,length=1000) private String reason;
    @Column(nullable=false,length=24) private String status="DRAFT";
    @Column(nullable=false,length=24) private String taxTreatment="EXPENSE";
    @Column(columnDefinition="char(36)") private String taxCodeId;
    @Column(columnDefinition="char(36)") private String offsetAccountId;
    @Column(nullable=false,columnDefinition="LONGTEXT") private String mappingJson;
    @Column(columnDefinition="LONGTEXT") private String mappingRuleJson;
    @Column(columnDefinition="LONGTEXT") private String numberingJson;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String preparedBy;
    @Column(length=30) private String number;
    @Column(columnDefinition="char(36)") private String postedBy;
    private Instant postedAt;
    @Column(nullable=false) private long activitySequence;
}
