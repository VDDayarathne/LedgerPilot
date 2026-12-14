package com.ledgerpilot.ledgerpilot_backend.documents.persistence;

import com.ledgerpilot.ledgerpilot_backend.documents.domain.DocumentRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import java.util.Optional;

public interface DocumentRepository extends JpaRepository<DocumentRecord,String> {
    interface Usage { long getCount(); long getBytes(); }
    @Query("select count(d) as count, coalesce(sum(d.byteSize),0) as bytes from DocumentRecord d where d.tenantId=:tenant")
    Usage usage(String tenant);
    Optional<DocumentRecord> findByTenantIdAndId(String tenant, String id);
    Optional<DocumentRecord> findByTenantIdAndUploaderIdAndUploadKey(String tenant, String uploader, String uploadKey);
    boolean existsByTenantIdAndSha256AndIdNot(String tenant, String hash, String id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DocumentRecord d where d.tenantId=:tenant and d.id=:id")
    Optional<DocumentRecord> lock(String tenant, String id);
    @Query("select d from DocumentRecord d where d.tenantId=:tenant and (:all=true or d.uploaderId=:actor) and (:status='' or d.status=:status) order by d.createdAt desc, d.id desc")
    Page<DocumentRecord> visible(String tenant, String actor, boolean all, String status, Pageable page);
    @Query("select d from DocumentRecord d where d.tenantId=:tenant and (:all=true or d.uploaderId=:actor) and (:status='' or d.status=:status) and lower(d.filename) like :term escape '!'")
    Page<DocumentRecord> visibleSorted(String tenant, String actor, boolean all, String status, String term, Pageable page);
}
