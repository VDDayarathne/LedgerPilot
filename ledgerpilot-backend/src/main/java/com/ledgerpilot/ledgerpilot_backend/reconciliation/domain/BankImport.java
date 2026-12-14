package com.ledgerpilot.ledgerpilot_backend.reconciliation.domain;
import com.ledgerpilot.ledgerpilot_backend.common.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
@Entity @Table(name="bank_imports") @Getter @Setter @NoArgsConstructor
public class BankImport extends BaseEntity {
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String tenantId;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String bankAccountId;
    @Column(nullable=false,length=160,updatable=false) private String filename;
    @Column(nullable=false,length=64,updatable=false) private String sha256;
    @Lob @Column(nullable=false,columnDefinition="LONGBLOB",updatable=false) private byte[] encryptedSource;
    @Column(nullable=false,columnDefinition="LONGTEXT",updatable=false) private String normalizedJson;
    @Column(nullable=false,updatable=false) private int rowCount;
    @Column(nullable=false,columnDefinition="char(36)",updatable=false) private String createdBy;
    @Column(nullable=false,length=20) private String status="PREVIEW";
    @Column(columnDefinition="char(36)") private String committedBy;
    private Instant committedAt;
    @Column(length=64) private String commitRequestHash;
    @Column(columnDefinition="LONGTEXT") private String outcomesJson;
    @Column(length=1000) private String commitReason;
    @Column(nullable=false) private int insertedCount;
    @Column(nullable=false) private int duplicateCount;
}
