package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseNotification;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface NotificationRepository extends JpaRepository<ExpenseNotification,String>{
    Page<ExpenseNotification> findAllByTenantIdAndRecipientIdOrderByCreatedAtDesc(String tenant,String recipient,Pageable page);
    Optional<ExpenseNotification> findByTenantIdAndRecipientIdAndId(String tenant,String recipient,String id);
    boolean existsByTenantIdAndDedupeKey(String tenant,String key);
    long countByTenantIdAndRecipientIdAndReadAtIsNull(String tenant,String recipient);
}
