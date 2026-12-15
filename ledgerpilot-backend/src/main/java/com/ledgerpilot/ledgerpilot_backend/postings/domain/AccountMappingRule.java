package com.ledgerpilot.ledgerpilot_backend.postings.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
@Entity @Table(name="account_mapping_rules") @Getter @Setter @NoArgsConstructor
public class AccountMappingRule extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String familyId;
    @Column(nullable=false,updatable=false) private int revision;
    @Column(nullable=false) private boolean active=true;
    @Column(nullable=false,length=120,updatable=false) private String name;
    @Column(nullable=false,updatable=false) private int priority;
    @Column(nullable=false,columnDefinition="char(3)",updatable=false) private String currency;
    @Column(columnDefinition="char(36)",updatable=false) private String categoryId;
    @Column(columnDefinition="char(36)",updatable=false) private String departmentId;
    @Column(updatable=false) private LocalDate validFrom;
    @Column(updatable=false) private LocalDate validUntil;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String debitAccountId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String offsetAccountId;
    @Column(nullable=false,length=24,updatable=false) private String taxTreatment;
    @Column(columnDefinition="char(36)",updatable=false) private String taxCodeId;
    @Column(nullable=false,length=500,updatable=false) private String reason;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String actorId;
}
