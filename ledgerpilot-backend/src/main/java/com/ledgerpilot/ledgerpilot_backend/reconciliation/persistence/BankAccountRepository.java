package com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.BankAccount;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface BankAccountRepository extends JpaRepository<BankAccount,String>{
    List<BankAccount> findAllByTenantIdOrderByName(String tenant);
    Optional<BankAccount> findByTenantIdAndId(String tenant,String id);
    Optional<BankAccount> findByTenantIdAndLedgerAccountId(String tenant,String account);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select b from BankAccount b where b.tenantId=:tenant and b.id=:id") Optional<BankAccount> lock(String tenant,String id);
}
