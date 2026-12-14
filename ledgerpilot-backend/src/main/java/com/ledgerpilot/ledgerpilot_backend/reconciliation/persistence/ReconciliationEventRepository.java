package com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.ReconciliationEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
public interface ReconciliationEventRepository extends JpaRepository<ReconciliationEvent,String>{
    // A group has one confirmation followed by at most one unmatch. SQL timestamp precision can tie.
    @Query("select e from ReconciliationEvent e where e.tenantId=:tenant and e.groupId=:group order by e.createdAt desc,case when e.action='UNMATCHED' then 0 else 1 end,e.id desc")
    List<ReconciliationEvent> findAllByTenantIdAndGroupIdOrderByCreatedAtDesc(String tenant,String group);
}
