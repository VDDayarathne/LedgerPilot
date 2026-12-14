package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseDepartment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface DepartmentRepository extends JpaRepository<ExpenseDepartment,String>{
    Optional<ExpenseDepartment> findByTenantIdAndId(String tenant,String id);
    List<ExpenseDepartment> findAllByTenantIdOrderByCodeAsc(String tenant);
    boolean existsByTenantIdAndCode(String tenant,String code);
}
