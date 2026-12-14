package com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.ReconciliationEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ReconciliationEventRepository extends JpaRepository<ReconciliationEvent,String>{List<ReconciliationEvent> findAllByTenantIdAndGroupIdOrderByCreatedAtDesc(String tenant,String group);}
