package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.NotificationTemplate;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate,String> {
    Optional<NotificationTemplate> findByTenantIdAndId(String tenant,String id);
    Optional<NotificationTemplate> findFirstByTenantIdAndEventTypeOrderByRevisionDesc(String tenant,String event);
    Page<NotificationTemplate> findByTenantIdAndEventTypeOrderByRevisionDesc(String tenant,String event,Pageable page);
}
