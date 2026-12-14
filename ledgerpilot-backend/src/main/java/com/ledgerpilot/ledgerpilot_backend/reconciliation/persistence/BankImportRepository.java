package com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.BankImport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.util.Optional;
public interface BankImportRepository extends JpaRepository<BankImport,String>{
    Optional<BankImport> findByTenantIdAndBankAccountIdAndId(String tenant,String bank,String id);
    Optional<BankImport> findByTenantIdAndBankAccountIdAndSha256(String tenant,String bank,String hash);
    Page<BankImport> findAllByTenantIdAndBankAccountId(String tenant,String bank,Pageable page);
    Page<BankImport> findAllByTenantIdAndBankAccountIdOrderByCreatedAtDesc(String tenant,String bank,Pageable page);
}
