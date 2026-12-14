package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface CategoryRepository extends JpaRepository<ExpenseCategory,String>{
    Optional<ExpenseCategory> findByTenantIdAndId(String tenant,String id);
    List<ExpenseCategory> findAllByTenantIdOrderByCodeAsc(String tenant);
    boolean existsByTenantIdAndCode(String tenant,String code);
}
