package com.ledgerpilot.ledgerpilot_backend.postings.persistence;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.AccountMappingRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.util.*;
public interface AccountMappingRuleRepository extends JpaRepository<AccountMappingRule,String> {
    Optional<AccountMappingRule> findByTenantIdAndId(String tenant,String id);
    Optional<AccountMappingRule> findFirstByTenantIdAndFamilyIdOrderByRevisionDesc(String tenant,String family);
    List<AccountMappingRule> findByTenantIdAndActiveTrueOrderByPriorityAsc(String tenant);
    Page<AccountMappingRule> findByTenantIdOrderByCreatedAtDescIdDesc(String tenant,Pageable page);
}
