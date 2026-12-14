package com.ledgerpilot.ledgerpilot_backend.documents.persistence;

import com.ledgerpilot.ledgerpilot_backend.documents.domain.ExtractionJob;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.*;

public interface JobRepository extends JpaRepository<ExtractionJob,String> {
    @Query("select j.id from ExtractionJob j where ((j.status in ('QUEUED','FAILED_RETRYABLE') and j.availableAt<=:now) or (j.status='RUNNING' and j.leaseUntil<=:now)) order by j.availableAt, j.id")
    List<String> due(Instant now, Pageable page);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from ExtractionJob j where j.id=:id")
    Optional<ExtractionJob> lock(String id);
    Optional<ExtractionJob> findByTenantIdAndDocumentId(String tenant, String document);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from ExtractionJob j where j.tenantId=:tenant and j.documentId=:document")
    Optional<ExtractionJob> lockByTenantAndDocument(String tenant, String document);
}
