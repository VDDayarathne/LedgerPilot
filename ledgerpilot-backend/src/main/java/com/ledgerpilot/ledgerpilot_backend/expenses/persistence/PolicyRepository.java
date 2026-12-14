package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ApprovalPolicy;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface PolicyRepository extends JpaRepository<ApprovalPolicy,String>{
    Optional<ApprovalPolicy> findByTenantIdAndId(String tenant,String id);
    Optional<ApprovalPolicy> findFirstByTenantIdAndFamilyIdOrderByRevisionDesc(String tenant,String family);
    List<ApprovalPolicy> findAllByTenantIdAndActiveTrueOrderByPriorityAsc(String tenant);
    Page<ApprovalPolicy> findAllByTenantIdOrderByCreatedAtDesc(String tenant,Pageable page);
}
