package com.ledgerpilot.ledgerpilot_backend.accounting.persistence;

import com.ledgerpilot.ledgerpilot_backend.accounting.domain.AccountingPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.time.LocalDate;
import java.util.Optional;

public interface PeriodRepository extends JpaRepository<AccountingPeriod, String> {
    Optional<AccountingPeriod> findByTenantIdAndId(String tenantId, String id);
    Page<AccountingPeriod> findAllByTenantIdOrderByStartDateDesc(String tenantId, Pageable pageable);
    boolean existsByTenantIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(String tenantId, LocalDate end, LocalDate start);
    Optional<AccountingPeriod> findByTenantIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(String tenantId, LocalDate date, LocalDate sameDate);
    Page<AccountingPeriod> findAllByTenantId(String tenantId, Pageable pageable);
    long countByTenantIdAndClosedFalse(String tenantId);
}
