package com.ledgerpilot.ledgerpilot_backend.postings.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="report_views") @Getter @Setter
public class ReportView extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String ownerId;
    @Column(nullable=false,length=100) private String name;
    @Column(nullable=false,length=16,updatable=false) private String kind;
    @Column(nullable=false,length=7) private String endMonth;
    @Column(nullable=false) private boolean rolling;
    @Column(nullable=false,length=16) private String chart;
    @Column(nullable=false,length=200) private String widgets;
}
