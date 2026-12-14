package com.ledgerpilot.ledgerpilot_backend.expenses.persistence;
import com.ledgerpilot.ledgerpilot_backend.expenses.domain.ExpenseRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
public interface ExpenseRepository extends JpaRepository<ExpenseRecord,String>{
    Optional<ExpenseRecord> findByTenantIdAndId(String tenant,String id);
    Optional<ExpenseRecord> findByTenantIdAndDocumentId(String tenant,String document);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select e from ExpenseRecord e where e.tenantId=:tenant and e.id=:id")
    Optional<ExpenseRecord> lock(String tenant,String id);
    @Query("select count(e)>0 from ExpenseRecord e where e.tenantId=:tenant and e.sourceHash=:hash and e.id<>:id and e.status in ('SUBMITTED','APPROVED')")
    boolean conflictingSource(String tenant,String hash,String id);
    @Query("select e from ExpenseRecord e where e.tenantId=:tenant and (:all=true or e.submitterId=:actor) and (:status='' or e.status=:status) and (:category='' or e.categoryId=:category) and (:department='' or e.departmentId=:department) and (:fromDate is null or e.expenseDate>=:fromDate) and (:toDate is null or e.expenseDate<=:toDate) and (lower(e.merchant) like :term escape '!' or lower(e.description) like :term escape '!') order by e.createdAt desc,e.id desc")
    Page<ExpenseRecord> search(String tenant,String actor,boolean all,String status,String category,String department,LocalDate fromDate,LocalDate toDate,String term,Pageable page);
    @Query("select e from ExpenseRecord e where e.tenantId=:tenant and (:all=true or e.submitterId=:actor) and (:status='' or e.status=:status) and (:category='' or e.categoryId=:category) and (:department='' or e.departmentId=:department) and (:fromDate is null or e.expenseDate>=:fromDate) and (:toDate is null or e.expenseDate<=:toDate) and (lower(e.merchant) like :term escape '!' or lower(e.description) like :term escape '!')")
    Page<ExpenseRecord> searchSorted(String tenant,String actor,boolean all,String status,String category,String department,LocalDate fromDate,LocalDate toDate,String term,Pageable page);
    interface StateCount{String getStatus();long getCount();}
    @Query("select e.status as status,count(e) as count from ExpenseRecord e where e.tenantId=:tenant and (:all=true or e.submitterId=:actor) group by e.status")
    List<StateCount> counts(String tenant,String actor,boolean all);
    interface CurrencyTotals{String getCurrency();BigDecimal getDraft();BigDecimal getSubmitted();BigDecimal getApproved();}
    @Query("select e.currency as currency,sum(case when e.status='DRAFT' then e.total else 0 end) as draft,sum(case when e.status='SUBMITTED' then e.total else 0 end) as submitted,sum(case when e.status='APPROVED' then e.total else 0 end) as approved from ExpenseRecord e where e.tenantId=:tenant and (:all=true or e.submitterId=:actor) group by e.currency order by e.currency")
    List<CurrencyTotals> totals(String tenant,String actor,boolean all);
}
