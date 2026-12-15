package com.ledgerpilot.ledgerpilot_backend.masterdata.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity @Table(name="master_records") @Getter @Setter @NoArgsConstructor
public class MasterRecord extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=30,updatable=false) private MasterKind kind;
    @Column(nullable=false,length=32,updatable=false) private String code;
    @Column(nullable=false,length=160) private String name;
    @Column(nullable=false,length=500) private String description="";
    @Column(columnDefinition="char(36)") private String branchId;
    private Integer paymentDays;
    private LocalDate validFrom;
    private LocalDate validUntil;
    @Column(nullable=false) private boolean active=true;
}
