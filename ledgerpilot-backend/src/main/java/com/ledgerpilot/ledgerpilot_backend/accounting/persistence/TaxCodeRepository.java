package com.ledgerpilot.ledgerpilot_backend.accounting.persistence;

import com.ledgerpilot.ledgerpilot_backend.accounting.domain.TaxCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.util.Optional;

public interface TaxCodeRepository extends JpaRepository<TaxCode, String> {
    Optional<TaxCode> findByTenantIdAndId(String tenantId, String id);
    boolean existsByTenantIdAndCode(String tenantId, String code);
    boolean existsByTenantIdAndAccountIdAndActiveTrue(String tenantId, String accountId);
    Page<TaxCode> findAllByTenantIdOrderByCodeAsc(String tenantId, Pageable pageable);
    Page<TaxCode> findAllByTenantId(String tenantId, Pageable pageable);
    long countByTenantIdAndActiveTrue(String tenantId);
}
