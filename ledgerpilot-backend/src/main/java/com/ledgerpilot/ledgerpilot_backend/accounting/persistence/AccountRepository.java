package com.ledgerpilot.ledgerpilot_backend.accounting.persistence;

import com.ledgerpilot.ledgerpilot_backend.accounting.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<LedgerAccount, String> {
    Optional<LedgerAccount> findByTenantIdAndId(String tenantId, String id);
    boolean existsByTenantIdAndCode(String tenantId, String code);
    long countByTenantId(String tenantId);
    long countByTenantIdAndActiveTrue(String tenantId);

    @Query("select a from LedgerAccount a where a.tenantId = :tenantId and (:type is null or a.type = :type) and (:active is null or a.active = :active) and (lower(a.name) like :term escape '!' or lower(a.code) like :term escape '!') order by a.code")
    Page<LedgerAccount> search(String tenantId, AccountType type, Boolean active, String term, Pageable pageable);
    @Query("select a from LedgerAccount a where a.tenantId = :tenantId and (:type is null or a.type = :type) and (:active is null or a.active = :active) and (lower(a.name) like :term escape '!' or lower(a.code) like :term escape '!')")
    Page<LedgerAccount> searchSorted(String tenantId, AccountType type, Boolean active, String term, Pageable pageable);
}
