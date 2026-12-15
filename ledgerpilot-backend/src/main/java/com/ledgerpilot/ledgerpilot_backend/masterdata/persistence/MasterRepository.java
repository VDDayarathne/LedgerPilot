package com.ledgerpilot.ledgerpilot_backend.masterdata.persistence;

import com.ledgerpilot.ledgerpilot_backend.masterdata.domain.*;
import org.springframework.data.jpa.repository.*;
import java.util.Optional;

public interface MasterRepository extends JpaRepository<MasterRecord,String>, JpaSpecificationExecutor<MasterRecord> {
    Optional<MasterRecord> findByTenantIdAndId(String tenant,String id);
    boolean existsByTenantIdAndKindAndCode(String tenant,MasterKind kind,String code);
    boolean existsByTenantIdAndBranchIdAndActiveTrue(String tenant,String branch);
    long countByTenantIdAndKind(String tenant,MasterKind kind);
}
