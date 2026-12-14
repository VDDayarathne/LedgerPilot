package com.ledgerpilot.ledgerpilot_backend;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import com.ledgerpilot.ledgerpilot_backend.postings.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.domain.MembershipStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class JournalIntegrationTests extends JournalTestFixture {
    @Test void approvedSnapshotProducesExactExpensedAndRecoverableBalancedLines()throws Exception{
        var s=setup();var gross=createJournal(s,false);assertEquals("118.00",gross.path("debitTotal").asText());assertEquals(2,gross.path("lines").size());assertEquals("118.00",gross.path("lines").get(0).path("debit").asText());
        String id=gross.path("id").asText();send(s.owner(),put("/api/v1/journals/"+id),Map.of("draft",draft(s,true),"version",gross.path("version").asLong())).andExpect(status().isOk());var recovered=journal(s.owner(),id).path("journal");assertEquals(3,recovered.path("lines").size());assertEquals("100.00",recovered.path("lines").get(0).path("debit").asText());assertEquals("18.00",recovered.path("lines").get(1).path("debit").asText());assertEquals("118.00",recovered.path("lines").get(2).path("credit").asText());
        call(s.owner(),get("/api/v1/ledger/trial-balance")).andExpect(jsonPath("$.debitTotal").value("0.00"));
        var source=journal(s.owner(),id).path("approvedSource");assertEquals(s.expense(),source.path("expenseId").asText());assertEquals(s.cost(),source.path("accountId").asText());
    }
    @Test void reviewRejectionReopenPostingReplayAndImmutableHistoryAreEnforced()throws Exception{
        var s=setup();String id=createJournal(s,true).path("id").asText();journalAction(s.accountant(),id,"post",0,"Too early").andExpect(status().isConflict());journalAction(s.owner(),id,"reject");
        send(s.owner(),put("/api/v1/journals/"+id),Map.of("draft",draft(s,false),"version",0)).andExpect(status().isConflict());send(s.owner(),put("/api/v1/journals/"+id),Map.of("draft",draft(s,true),"version",jversion(s.owner(),id))).andExpect(status().isOk());journalAction(s.owner(),id,"review");
        send(s.owner(),put("/api/v1/journals/"+id),Map.of("draft",draft(s,false),"version",jversion(s.owner(),id))).andExpect(status().isConflict());journalAction(s.owner(),id,"reopen");journalAction(s.owner(),id,"review");
        long v=jversion(s.accountant(),id);journalAction(s.owner(),id,"post",v,"Owner cannot post").andExpect(status().isForbidden());var p=node(journalAction(s.accountant(),id,"post",v,"Explicit accountant review complete").andExpect(status().isOk()));assertEquals("JN-000001",p.path("number").asText());
        var replay=node(journalAction(s.accountant(),id,"post",v,"Explicit accountant review complete").andExpect(status().isOk()));assertEquals(p.path("number"),replay.path("number"));journalAction(s.accountant(),id,"post",v,"Changed request").andExpect(status().isConflict());assertEquals(1,outbox.countByTenantIdAndJournalId(s.owner().tenant(),id));
        for(var action:List.of("reject","reopen","review"))journalAction(s.owner(),id,action,jversion(s.owner(),id),"Cannot alter posted").andExpect(status().isConflict());send(s.owner(),put("/api/v1/journals/"+id),Map.of("draft",draft(s,false),"version",jversion(s.owner(),id))).andExpect(status().isConflict());
        assertEquals(7,journal(s.owner(),id).path("history").size());assertEquals("POSTED",journal(s.owner(),id).path("history").get(0).path("snapshot").path("status").asText());
    }
    @Test void periodsAndAccountsAreRevalidatedWhenReviewAndPostAreRequested()throws Exception{
        var s=setup();String id=createJournal(s,false).path("id").asText();journalAction(s.owner(),id,"review");periodState(s,true,0);journalAction(s.accountant(),id,"post",jversion(s.accountant(),id),"Closed period").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PERIOD_CLOSED"));assertEquals(0,outbox.countByTenantIdAndJournalId(s.owner().tenant(),id));periodState(s,false,1);
        send(s.owner(),put("/api/v1/ledger/accounts/"+s.cost()),Map.of("name","Test cost","active",false,"version",0)).andExpect(status().isOk());journalAction(s.accountant(),id,"post",jversion(s.accountant(),id),"Inactive account").andExpect(status().isConflict());send(s.owner(),put("/api/v1/ledger/accounts/"+s.cost()),Map.of("name","Test cost","active",true,"version",1)).andExpect(status().isOk());journalAction(s.accountant(),id,"post");
    }
    @Test void taxDefinitionsMustMatchApprovedTaxAndRemainActiveAtPosting()throws Exception{
        var s=setup();String wrongAcc=account(s.owner(),"1410","ASSET");String wrong=id(send(s.owner(),post("/api/v1/ledger/tax-codes"),Map.of("code","WRONG","name","Wrong input tax","rate","17","accountId",wrongAcc,"recoverable",true)).andExpect(status().isCreated()));var d=draft(s,true);d.put("taxCodeId",wrong);send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",s.expense(),"draft",d)).andExpect(status().is(422)).andExpect(jsonPath("$.code").value("SOURCE_TAX_MISMATCH"));
        String id=createJournal(s,true).path("id").asText();journalAction(s.owner(),id,"review");send(s.owner(),patch("/api/v1/ledger/tax-codes/"+s.tax()),Map.of("active",false,"version",0)).andExpect(status().isOk());journalAction(s.accountant(),id,"post",jversion(s.accountant(),id),"Inactive tax").andExpect(status().is(422));
    }
    @Test void everyJournalResourceAndIndirectMappingIsTenantScopedAndRolesAreSeparate()throws Exception{
        var s=setup();String id=createJournal(s,false).path("id").asText();var foreign=owner();var viewer=member(s.owner(),Role.VIEWER);var employee=member(s.owner(),Role.EMPLOYEE);var admin=member(s.owner(),Role.ADMIN);
        call(foreign,get("/api/v1/journals/"+id)).andExpect(status().isNotFound());journalAction(foreign,id,"review",0,"Intrusion").andExpect(status().isNotFound());send(foreign,post("/api/v1/journals"),Map.of("expenseId",s.expense(),"draft",draft(s,false))).andExpect(status().isNotFound());call(foreign,get("/api/v1/journals")).andExpect(jsonPath("$.totalElements").value(0));call(foreign,get("/api/v1/ledger/trial-balance")).andExpect(jsonPath("$.accounts.length()").value(0));
        for(var denied:List.of(employee,admin,s.approver())){call(denied,get("/api/v1/journals")).andExpect(status().isForbidden());call(denied,get("/api/v1/ledger/journal-export")).andExpect(status().isForbidden());journalAction(denied,id,"review",0,"Denied").andExpect(status().isForbidden());}
        call(viewer,get("/api/v1/journals/"+id)).andExpect(status().isOk());journalAction(viewer,id,"review",0,"Read only").andExpect(status().isForbidden());
        var d=draft(s,false);d.put("lineAccountIds",List.of(account(foreign,"5000","EXPENSE")));send(s.owner(),put("/api/v1/journals/"+id),Map.of("draft",d,"version",0)).andExpect(status().isNotFound());
    }
    @Test void rejectedUnapprovedForeignCurrencyAndFinancialOverridesFailClosed()throws Exception{
        var s=setup();String cat=node(call(s.owner(),get("/api/v1/expenses/configuration"))).path("categories").get(0).path("id").asText();String unapproved=create(s.owner(),cat).path("id").asText();send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",unapproved,"draft",draft(s,false))).andExpect(status().isConflict());
        send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",s.expense(),"draft",draft(s,false),"debitTotal","1.00")).andExpect(status().isBadRequest());var d=draft(s,false);d.put("lineAccountIds",List.of(s.cost(),s.cost()));send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",s.expense(),"draft",d)).andExpect(status().is(422));d=draft(s,false);d.put("offsetAccountId",s.cost());send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",s.expense(),"draft",d)).andExpect(status().is(422));
        String doc=source(s.owner(),png(),false);long dv=node(call(s.owner(),get("/api/v1/documents/"+doc))).path("document").path("version").asLong();send(s.owner(),post("/api/v1/documents/"+doc+"/reviews"),Map.of("merchant","FX receipt","date","2026-12-01","currency","USD","subtotal","100.00","tax","18.00","total","118.00","reference","FX","reason","Synthetic foreign source","duplicateAcknowledged",true,"version",dv)).andExpect(status().isOk());var ps=spec(List.of(stage("FX check",1,s.approver())));ps.put("currency","USD");policy(s.owner(),ps);String fx=create(s.owner(),cat,doc).path("id").asText();action(s.owner(),fx,"submit");vote(s.approver(),fx,1,"APPROVE");send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",fx,"draft",draft(s,false))).andExpect(status().is(422)).andExpect(jsonPath("$.code").value("FX_NOT_SUPPORTED"));
    }
    @Test void fullReversalUsesOpenDateRetainsOriginalAndEnablesExplicitReplacement()throws Exception{
        var s=setup();String original=posted(s,true);var before=journal(s.owner(),original).path("journal");long v=before.path("version").asLong();
        send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",s.expense(),"replacesId",original,"draft",draft(s,true))).andExpect(status().isConflict());periodState(s,true,0);
        send(s.owner(),post("/api/v1/journals/"+original+"/reversals"),Map.of("accountingDate","2026-12-20","reason","Correction","version",v)).andExpect(status().isConflict());send(s.owner(),post("/api/v1/ledger/periods"),Map.of("name","January","startDate","2027-01-01","endDate","2027-01-31")).andExpect(status().isCreated());
        var body=Map.of("accountingDate","2027-01-01","reason","Correct the original account allocation","version",v);var reversed=node(send(s.owner(),post("/api/v1/journals/"+original+"/reversals"),body).andExpect(status().isCreated()));String rid=reversed.path("id").asText();assertEquals(rid,node(send(s.owner(),post("/api/v1/journals/"+original+"/reversals"),body).andExpect(status().isCreated())).path("id").asText());
        for(int i=0;i<before.path("lines").size();i++){assertEquals(before.path("lines").get(i).path("debit"),reversed.path("lines").get(i).path("credit"));assertEquals(before.path("lines").get(i).path("credit"),reversed.path("lines").get(i).path("debit"));}
        var replacement=draft(s,false);replacement.put("accountingDate","2027-01-02");send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",s.expense(),"replacesId",original,"draft",replacement)).andExpect(status().isConflict());
        journalAction(s.owner(),rid,"reject");send(s.owner(),put("/api/v1/journals/"+rid+"/reversal-draft"),Map.of("accountingDate","2027-01-01","reason","Reversal with correction evidence","version",jversion(s.owner(),rid))).andExpect(status().isOk());journalAction(s.owner(),rid,"review");journalAction(s.accountant(),rid,"post");
        assertEquals(v,jversion(s.owner(),original));assertEquals(before.path("lines"),journal(s.owner(),original).path("journal").path("lines"));call(s.owner(),get("/api/v1/ledger/trial-balance")).andExpect(jsonPath("$.balanced").value(true)).andExpect(jsonPath("$.netDebitTotal").value("0.00")).andExpect(jsonPath("$.netCreditTotal").value("0.00"));
        send(s.owner(),post("/api/v1/journals/"+rid+"/reversals"),Map.of("accountingDate","2027-01-02","reason","No reversal of reversal","version",jversion(s.owner(),rid))).andExpect(status().isConflict());var newer=node(send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",s.expense(),"replacesId",original,"draft",replacement)).andExpect(status().isCreated()));assertEquals(2,newer.path("generation").asInt());assertEquals(original,newer.path("replacesId").asText());journalAction(s.owner(),newer.path("id").asText(),"review");journalAction(s.accountant(),newer.path("id").asText(),"post");
    }
    @Test void concurrentPostingAndReversalCommandsHaveOneDurableOutcome()throws Exception{
        var s=setup();String id=createJournal(s,false).path("id").asText();journalAction(s.owner(),id,"review");long v=jversion(s.accountant(),id);var gate=new CountDownLatch(1);try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
            Callable<Integer> action=()->{gate.await();return journalAction(s.accountant(),id,"post",v,"Identical retry").andReturn().getResponse().getStatus();};var a=pool.submit(action);var b=pool.submit(action);gate.countDown();assertEquals(200,a.get(20,TimeUnit.SECONDS));assertEquals(200,b.get(20,TimeUnit.SECONDS));}
        assertEquals(1,outbox.countByTenantIdAndJournalId(s.owner().tenant(),id));assertEquals("JN-000001",journal(s.owner(),id).path("journal").path("number").asText());var body=Map.of("accountingDate","2026-12-15","reason","Concurrent reversal request","version",jversion(s.owner(),id));var gate2=new CountDownLatch(1);try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
            Callable<String> action=()->{gate2.await();return id(send(s.owner(),post("/api/v1/journals/"+id+"/reversals"),body).andExpect(status().isCreated()));};var a=pool.submit(action);var b=pool.submit(action);gate2.countDown();assertEquals(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS));}
        assertEquals(2,node(call(s.owner(),get("/api/v1/journals"))).path("totalElements").asInt());
    }
    @Test void suspendedAndSelfSubmittingAccountantsCannotPost()throws Exception{
        var s=setup();String id=createJournal(s,false).path("id").asText();journalAction(s.owner(),id,"review");var m=members.findByTenantIdAndUserId(s.owner().tenant(),s.accountant().user()).orElseThrow();m.setStatus(MembershipStatus.SUSPENDED);m=members.saveAndFlush(m);journalAction(s.accountant(),id,"post",jversion(s.owner(),id),"Suspended").andExpect(status().isForbidden());m.setStatus(MembershipStatus.ACTIVE);members.saveAndFlush(m);
        String cat=node(call(s.owner(),get("/api/v1/expenses/configuration"))).path("categories").get(0).path("id").asText(),expense=create(s.accountant(),cat).path("id").asText();action(s.accountant(),expense,"submit");vote(s.approver(),expense,1,"APPROVE");String own=id(send(s.accountant(),post("/api/v1/journals"),Map.of("expenseId",expense,"draft",draft(s,false))).andExpect(status().isCreated()));journalAction(s.accountant(),own,"review");journalAction(s.accountant(),own,"post",jversion(s.accountant(),own),"Self posting").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SELF_POSTING_DENIED"));
    }
    @Test void postingRecomputesStoredBalanceAndRejectsBalancedMappingTampering()throws Exception{
        var s=setup();String id=createJournal(s,false).path("id").asText();journalAction(s.owner(),id,"review");
        jdbc.update("update journal_lines set debit=debit+1 where tenant_id=? and journal_id=? and position=1",s.owner().tenant(),id);
        journalAction(s.accountant(),id,"post",jversion(s.owner(),id),"Detect imbalance").andExpect(status().is(422)).andExpect(jsonPath("$.code").value("JOURNAL_UNBALANCED"));
        jdbc.update("update journal_lines set credit=credit+1 where tenant_id=? and journal_id=? and position=2",s.owner().tenant(),id);
        journalAction(s.accountant(),id,"post",jversion(s.owner(),id),"Detect balanced tamper").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("JOURNAL_LINES_CHANGED"));assertEquals(0,outbox.countByTenantIdAndJournalId(s.owner().tenant(),id));
    }
    @Test void currencyRoundingAtHalfEvenBoundaryAndCsvFormulaEscapingAreDeterministic()throws Exception{
        var s=setup();String cat=node(call(s.owner(),get("/api/v1/expenses/configuration"))).path("categories").get(0).path("id").asText();String doc=source(s.owner(),png(),false);long dv=node(call(s.owner(),get("/api/v1/documents/"+doc))).path("document").path("version").asLong();
        send(s.owner(),post("/api/v1/documents/"+doc+"/reviews"),Map.of("merchant","Rounding fixture","date","2026-12-01","currency","LKR","subtotal","0.05","tax","0.00","total","0.05","reference","ROUND","reason","Half-even rounding fixture","duplicateAcknowledged",true,"version",dv)).andExpect(status().isOk());
        var f=fields(cat);f.put("lines",List.of(Map.of("description","=1+1\nquoted \"fixture\"","net","0.05","tax","0.00")));String exp=id(send(s.owner(),post("/api/v1/expenses"),Map.of("documentId",doc,"fields",f)).andExpect(status().isCreated()));action(s.owner(),exp,"submit");vote(s.approver(),exp,1,"APPROVE");
        String ta=account(s.owner(),"1420","ASSET"),code=id(send(s.owner(),post("/api/v1/ledger/tax-codes"),Map.of("code","HALFEVEN","name","Test half even","rate","10","accountId",ta,"recoverable",true)).andExpect(status().isCreated()));var d=draft(s,true);d.put("taxCodeId",code);String id=id(send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",exp,"draft",d)).andExpect(status().isCreated()));assertEquals(2,journal(s.owner(),id).path("journal").path("lines").size());journalAction(s.owner(),id,"review");journalAction(s.accountant(),id,"post");String csv=call(s.owner(),get("/api/v1/ledger/journal-export")).andReturn().getResponse().getContentAsString();assertTrue(csv.contains("\"'=1+1\nquoted \"\"fixture\"\"\""));assertTrue(csv.contains("0.05"));
    }
    @Test void periodClosureRacingPostingCannotProducePostingIntoAlreadyClosedPeriod()throws Exception{
        var s=setup();String id=createJournal(s,false).path("id").asText();journalAction(s.owner(),id,"review");long v=jversion(s.owner(),id);var gate=new CountDownLatch(1);
        try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
            var post=pool.submit(()->{gate.await();return journalAction(s.accountant(),id,"post",v,"Race period close").andReturn().getResponse().getStatus();});
            var close=pool.submit(()->{gate.await();return send(s.owner(),patch("/api/v1/ledger/periods/"+s.period()),Map.of("closed",true,"reason","Concurrent close","version",0)).andReturn().getResponse().getStatus();});gate.countDown();int result=post.get(20,TimeUnit.SECONDS);assertEquals(200,close.get(20,TimeUnit.SECONDS));assertTrue(result==200||result==409);assertEquals(result==200?"POSTED":"READY_FOR_REVIEW",journal(s.owner(),id).path("journal").path("status").asText());assertEquals(result==200?1:0,outbox.countByTenantIdAndJournalId(s.owner().tenant(),id));
        }
    }
    @Test void reportsAndCsvUsePostedLinesDateBoundsAndSafeTextOnly()throws Exception{
        var s=setup();String id=posted(s,false);var balance=node(call(s.owner(),get("/api/v1/ledger/trial-balance"))).path("accounts");assertEquals(2,balance.size());call(s.owner(),get("/api/v1/ledger/trial-balance?fromDate=2026-12-15")).andExpect(jsonPath("$.debitTotal").value("0.00"));call(s.owner(),get("/api/v1/ledger/trial-balance?fromDate=2026-12-15&toDate=2026-12-01")).andExpect(status().is(422));
        String csv=call(s.owner(),get("/api/v1/ledger/journal-export")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andReturn().getResponse().getContentAsString();assertTrue(csv.contains("JN-000001"));assertTrue(csv.contains("118.00"));assertEquals(3,csv.lines().count());
        assertEquals(s.expense(),journal(s.owner(),id).path("approvedSource").path("expenseId").asText());
    }
}
