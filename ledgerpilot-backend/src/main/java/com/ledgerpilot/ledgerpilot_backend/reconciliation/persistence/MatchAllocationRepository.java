package com.ledgerpilot.ledgerpilot_backend.reconciliation.persistence;
import com.ledgerpilot.ledgerpilot_backend.reconciliation.domain.MatchAllocation;
import org.springframework.data.jpa.repository.*;
import java.math.BigDecimal;
import java.util.List;
public interface MatchAllocationRepository extends JpaRepository<MatchAllocation,String>{
    List<MatchAllocation> findAllByTenantIdAndGroupIdOrderByCreatedAtAsc(String tenant,String group);
    interface Used {String getResourceId();BigDecimal getAmount();}
    @Query("select a.transactionId as resourceId,sum(a.amount) as amount from MatchAllocation a,ReconciliationGroup g where a.tenantId=:tenant and a.bankAccountId=:bank and g.tenantId=a.tenantId and g.id=a.groupId and g.status='CONFIRMED' group by a.transactionId") List<Used> usedTransactions(String tenant,String bank);
    @Query("select a.journalLineId as resourceId,sum(a.amount) as amount from MatchAllocation a,ReconciliationGroup g where a.tenantId=:tenant and a.bankAccountId=:bank and g.tenantId=a.tenantId and g.id=a.groupId and g.status='CONFIRMED' group by a.journalLineId") List<Used> usedLines(String tenant,String bank);
}
