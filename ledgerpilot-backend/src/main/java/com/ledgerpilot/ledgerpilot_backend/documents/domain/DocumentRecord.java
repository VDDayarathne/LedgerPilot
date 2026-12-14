package com.ledgerpilot.ledgerpilot_backend.documents.domain;

import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name = "documents") @Getter @Setter @NoArgsConstructor
public class DocumentRecord extends BaseEntity {
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String tenantId;
    @Column(nullable=false, columnDefinition="char(36)", updatable=false) private String uploaderId;
    @Column(nullable=false, length=180, updatable=false) private String filename;
    @Column(nullable=false, length=40, updatable=false) private String mediaType;
    @Column(nullable=false, updatable=false) private long byteSize;
    @Column(nullable=false, columnDefinition="char(64)", updatable=false) private String sha256;
    @Column(nullable=false, length=100, updatable=false) private String storageKey;
    @Column(nullable=false, length=24) private String scanStatus = "QUARANTINED";
    @Column(nullable=false, length=30) private String status = "QUEUED";
    @Column(nullable=false, length=36, updatable=false) private String uploadKey;

    public DocumentRecord(String id, String tenant, String uploader, String filename, String media, long size, String hash, String key, String uploadKey) {
        this.id=id; tenantId=tenant; uploaderId=uploader; this.filename=filename; mediaType=media; byteSize=size;
        sha256=hash; storageKey=key; this.uploadKey=uploadKey;
    }
}
