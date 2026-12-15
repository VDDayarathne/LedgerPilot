package com.ledgerpilot.ledgerpilot_backend.postings.persistence;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.Journal;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.*;
public interface JournalRepository extends JpaRepository<Journal,String>{
    boolean existsByTenantIdAndNumber(String tenant,String number);
    Optional<Journal> findByTenantIdAndId(String tenant,String id);
    Optional<Journal> findByTenantIdAndReversesId(String tenant,String id);
    Optional<Journal> findFirstByTenantIdAndExpenseIdAndKindOrderByGenerationDesc(String tenant,String expense,String kind);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select j from Journal j where j.tenantId=:tenant and j.id=:id") Optional<Journal> lock(String tenant,String id);
    @Query("select j from Journal j where j.tenantId=:tenant and (:state='' or j.status=:state) and (:expense='' or j.expenseId=:expense) and (:fromDate is null or j.accountingDate>=:fromDate) and (:toDate is null or j.accountingDate<=:toDate) order by j.createdAt desc,j.id desc")
    Page<Journal> search(String tenant,String state,String expense,LocalDate fromDate,LocalDate toDate,Pageable page);
    @Query("select j from Journal j where j.tenantId=:tenant and (:state='' or j.status=:state) and (:expense='' or j.expenseId=:expense) and (:fromDate is null or j.accountingDate>=:fromDate) and (:toDate is null or j.accountingDate<=:toDate)")
    Page<Journal> searchSorted(String tenant,String state,String expense,LocalDate fromDate,LocalDate toDate,Pageable page);
}
