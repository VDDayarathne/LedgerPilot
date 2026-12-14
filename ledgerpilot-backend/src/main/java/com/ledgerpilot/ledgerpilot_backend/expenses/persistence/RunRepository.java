package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ApprovalRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface RunRepository extends JpaRepository<ApprovalRun,String>{
    Optional<ApprovalRun> findByTenantIdAndId(String tenant,String id);
    List<ApprovalRun> findAllByTenantIdAndExpenseIdOrderByNumberDesc(String tenant,String expense);
}
