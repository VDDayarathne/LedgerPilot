package com.ledgerpilot.ledgerpilot_backend.documents.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="extraction_jobs") @Getter @Setter @NoArgsConstructor
public class ExtractionJob extends BaseEntity {
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String tenantId;
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String documentId;
    @Column(nullable=false, columnDefinition="char(36)") private String requestedBy;
    @Column(nullable=false, length=30) private String status="QUEUED";
    @Column(nullable=false) private int attempts;
    @Column(nullable=false) private Instant availableAt=Instant.now();
    private Instant leaseUntil;
    @Column(length=36) private String leaseToken;
    @Column(length=80) private String errorCode;

    public ExtractionJob(String tenant, String document, String actor) { tenantId=tenant; documentId=document; requestedBy=actor; }
}
