package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.NotificationDispatch;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface NotificationDispatchRepository extends JpaRepository<NotificationDispatch,String> {
    boolean existsByTenantIdAndDedupeKey(String tenant,String key);
    Page<NotificationDispatch> findByTenantIdOrderByCreatedAtDescIdDesc(String tenant,Pageable page);
}
