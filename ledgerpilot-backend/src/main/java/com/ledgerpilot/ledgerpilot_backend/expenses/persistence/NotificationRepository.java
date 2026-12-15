package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseNotification;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;
public interface NotificationRepository extends JpaRepository<ExpenseNotification,String>{
    Page<ExpenseNotification> findAllByTenantIdAndRecipientIdOrderByCreatedAtDesc(String tenant,String recipient,Pageable page);
    Optional<ExpenseNotification> findByTenantIdAndRecipientIdAndId(String tenant,String recipient,String id);
    boolean existsByTenantIdAndDedupeKey(String tenant,String key);
    long countByTenantIdAndRecipientIdAndReadAtIsNull(String tenant,String recipient);
    @Query("select n from ExpenseNotification n, ExpenseRecord e where n.tenantId=:tenant and n.recipientId=:recipient and e.tenantId=n.tenantId and e.id=n.expenseId and (:all=true or e.submitterId=:recipient) order by n.createdAt desc,n.id desc")
    Page<ExpenseNotification> visible(String tenant,String recipient,boolean all,Pageable page);
    @Query("select count(n) from ExpenseNotification n, ExpenseRecord e where n.tenantId=:tenant and n.recipientId=:recipient and n.readAt is null and e.tenantId=n.tenantId and e.id=n.expenseId and (:all=true or e.submitterId=:recipient)")
    long unreadVisible(String tenant,String recipient,boolean all);
}
