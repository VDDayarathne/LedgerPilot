package com.ledgerpilot.ledgerpilot_backend.postings.persistence;
import com.ledgerpilot.ledgerpilot_backend.postings.domain.JournalLine;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
public interface JournalLineRepository extends JpaRepository<JournalLine,String>{
    interface BankLine {String getId();String getJournalId();String getNumber();LocalDate getAccountingDate();String getKind();String getCurrency();String getAccountId();String getDescription();BigDecimal getDebit();BigDecimal getCredit();}
    @Query("select l.id as id,j.id as journalId,j.number as number,j.accountingDate as accountingDate,j.kind as kind,j.currency as currency,l.accountId as accountId,l.description as description,l.debit as debit,l.credit as credit from JournalLine l,Journal j where l.tenantId=:tenant and j.tenantId=l.tenantId and j.id=l.journalId and j.status='POSTED' and l.accountId=:account and (:fromDate is null or j.accountingDate>=:fromDate) and (:toDate is null or j.accountingDate<=:toDate) order by j.accountingDate desc,j.number desc,l.position")
    Page<BankLine> bankLines(String tenant,String account,LocalDate fromDate,LocalDate toDate,Pageable page);
    @Query("select l.id as id,j.id as journalId,j.number as number,j.accountingDate as accountingDate,j.kind as kind,j.currency as currency,l.accountId as accountId,l.description as description,l.debit as debit,l.credit as credit from JournalLine l,Journal j where l.tenantId=:tenant and j.tenantId=l.tenantId and j.id=l.journalId and j.status='POSTED' and l.accountId=:account and (:fromDate is null or j.accountingDate>=:fromDate) and (:toDate is null or j.accountingDate<=:toDate)")
    Page<BankLine> bankLinesSorted(String tenant,String account,LocalDate fromDate,LocalDate toDate,Pageable page);
    @Query("select l.id as id,j.id as journalId,j.number as number,j.accountingDate as accountingDate,j.kind as kind,j.currency as currency,l.accountId as accountId,l.description as description,l.debit as debit,l.credit as credit from JournalLine l,Journal j where l.tenantId=:tenant and j.tenantId=l.tenantId and j.id=l.journalId and j.status='POSTED' and l.accountId=:account and l.id=:id")
    Optional<BankLine> bankLine(String tenant,String account,String id);
    List<JournalLine> findAllByTenantIdAndJournalIdOrderByPosition(String tenant,String journal);
    void deleteAllByTenantIdAndJournalId(String tenant,String journal);
    interface Balance {String getAccountId();String getAccountCode();BigDecimal getDebit();BigDecimal getCredit();}
    @Query("select l.accountId as accountId,l.accountCode as accountCode,sum(l.debit) as debit,sum(l.credit) as credit from JournalLine l,Journal j where l.tenantId=:tenant and j.tenantId=l.tenantId and j.id=l.journalId and j.status='POSTED' and (:fromDate is null or j.accountingDate>=:fromDate) and (:toDate is null or j.accountingDate<=:toDate) group by l.accountId,l.accountCode order by l.accountCode")
    List<Balance> balance(String tenant,LocalDate fromDate,LocalDate toDate);
    interface ExportRow {String getNumber();LocalDate getAccountingDate();String getKind();String getExpenseId();String getCurrency();String getAccountCode();String getAccountName();String getDescription();BigDecimal getDebit();BigDecimal getCredit();}
    @Query("select j.number as number,j.accountingDate as accountingDate,j.kind as kind,j.expenseId as expenseId,j.currency as currency,l.accountCode as accountCode,l.accountName as accountName,l.description as description,l.debit as debit,l.credit as credit from JournalLine l,Journal j where l.tenantId=:tenant and j.tenantId=l.tenantId and j.id=l.journalId and j.status='POSTED' and (:fromDate is null or j.accountingDate>=:fromDate) and (:toDate is null or j.accountingDate<=:toDate) order by j.accountingDate,j.number,l.position")
    List<ExportRow> export(String tenant,LocalDate fromDate,LocalDate toDate,Pageable page);
}
