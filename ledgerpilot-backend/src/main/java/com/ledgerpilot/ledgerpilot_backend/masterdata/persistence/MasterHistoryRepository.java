package com.ledgerpilot.ledgerpilot_backend.masterdata.persistence;

import com.ledgerpilot.ledgerpilot_backend.masterdata.domain.MasterHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;

public interface MasterHistoryRepository extends JpaRepository<MasterHistory,String> {
    Page<MasterHistory> findByTenantIdAndRecordIdOrderByCreatedAtDescIdDesc(String tenant,String id,Pageable page);
}
