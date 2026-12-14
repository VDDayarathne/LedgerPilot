package com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.ReconciliationGroup;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
public interface ReconciliationGroupRepository extends JpaRepository<ReconciliationGroup,String>{
    Optional<ReconciliationGroup> findByTenantIdAndBankAccountIdAndId(String tenant,String bank,String id);
    Optional<ReconciliationGroup> findByTenantIdAndBankAccountIdAndConfirmedByAndRequestKeyHash(String tenant,String bank,String actor,String key);
    Page<ReconciliationGroup> findAllByTenantIdAndBankAccountIdOrderByCreatedAtDesc(String tenant,String bank,Pageable page);
}
