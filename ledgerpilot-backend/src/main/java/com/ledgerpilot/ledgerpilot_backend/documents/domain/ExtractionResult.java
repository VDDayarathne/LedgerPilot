package com.ledgerpilot.ledgerpilot_backend.documents.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="extraction_results") @Getter @NoArgsConstructor
public class ExtractionResult extends BaseEntity {
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String tenantId;
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String documentId;
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String jobId;
    @Column(nullable=false, updatable=false) private int attempt;
    @Column(nullable=false, columnDefinition="longtext", updatable=false) private String resultJson;
    public ExtractionResult(String tenant, String document, String job, int attempt, String json) {
        tenantId=tenant; documentId=document; jobId=job; this.attempt=attempt; resultJson=json;
    }
}
