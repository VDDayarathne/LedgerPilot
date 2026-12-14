package com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.BankTransaction;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.time.LocalDate;
import java.util.*;
public interface BankTransactionRepository extends JpaRepository<BankTransaction,String>{
    Optional<BankTransaction> findByTenantIdAndBankAccountIdAndId(String tenant,String bank,String id);
    List<BankTransaction> findAllByTenantIdAndBankAccountIdAndExternalKeyIn(String tenant,String bank,Collection<String> keys);
    List<BankTransaction> findAllByTenantIdAndBankAccountIdAndFingerprintIn(String tenant,String bank,Collection<String> hashes);
    @Query("select t from BankTransaction t where t.tenantId=:tenant and t.bankAccountId=:bank and (:fromDate is null or t.valueDate>=:fromDate) and (:toDate is null or t.valueDate<=:toDate) and (lower(t.description) like :term escape '!' or lower(t.reference) like :term escape '!' or lower(t.externalId) like :term escape '!') order by t.valueDate desc,t.createdAt desc,t.id")
    Page<BankTransaction> search(String tenant,String bank,LocalDate fromDate,LocalDate toDate,String term,Pageable page);
    @Query("select t from BankTransaction t where t.tenantId=:tenant and t.bankAccountId=:bank and (:fromDate is null or t.valueDate>=:fromDate) and (:toDate is null or t.valueDate<=:toDate) and (lower(t.description) like :term escape '!' or lower(t.reference) like :term escape '!' or lower(t.externalId) like :term escape '!')")
    Page<BankTransaction> searchSorted(String tenant,String bank,LocalDate fromDate,LocalDate toDate,String term,Pageable page);
}
