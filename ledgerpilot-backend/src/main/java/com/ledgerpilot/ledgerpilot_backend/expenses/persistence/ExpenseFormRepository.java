package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseForm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.util.Optional;
public interface ExpenseFormRepository extends JpaRepository<ExpenseForm,String> {
    Optional<ExpenseForm> findByTenantIdAndId(String tenant,String id);
    Optional<ExpenseForm> findFirstByTenantIdOrderByRevisionDesc(String tenant);
    Optional<ExpenseForm> findFirstByTenantIdAndPublishedAtIsNotNullOrderByRevisionDesc(String tenant);
    Page<ExpenseForm> findByTenantIdOrderByRevisionDesc(String tenant,Pageable page);
}
