package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface EventRepository extends JpaRepository<ExpenseEvent,String>{
    List<ExpenseEvent> findAllByTenantIdAndExpenseIdOrderByCreatedAtDesc(String tenant,String expense);
}
