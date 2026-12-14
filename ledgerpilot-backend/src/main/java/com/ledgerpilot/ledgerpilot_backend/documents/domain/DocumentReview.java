package com.ledgerpilot.ledgerpilot_backend.documents.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="document_reviews") @Getter @NoArgsConstructor
public class DocumentReview extends BaseEntity {
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String tenantId;
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String documentId;
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String reviewedBy;
    @Column(columnDefinition="char(36)", updatable=false) private String extractionId;
    @Column(nullable=false, columnDefinition="longtext", updatable=false) private String snapshotJson;
    public DocumentReview(String tenant, String document, String actor, String extraction, String json) {
        tenantId=tenant; documentId=document; reviewedBy=actor; extractionId=extraction; snapshotJson=json;
    }
}
