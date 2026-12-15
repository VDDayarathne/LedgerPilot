package com.ledgerpilot.ledgerpilot_backend.masterdata.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="master_history") @Getter @Setter @NoArgsConstructor
public class MasterHistory extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)") private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)") private String recordId;
    @Column(nullable=false,columnDefinition="char(36)") private String actorId;
    @Column(nullable=false,length=30) private String action;
    @Column(nullable=false,columnDefinition="text") private String snapshot;
}
