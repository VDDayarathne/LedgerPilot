package com.ledgerpilot.ledgerpilot_backend;

import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import com.ledgerpilot.ledgerpilot_backend.documents.application.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.identity.domain.UserAccount;
import com.ledgerpilot.ledgerpilot_backend.identity.persistence.UserRepository;
import com.ledgerpilot.ledgerpilot_backend.tenant.domain.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.persistence.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ExpenseWorkflowIntegrationTests extends ExpenseTestFixture {
    @Test void reviewedSourceExactAllocationsAndIdempotentDraftAreRequired()throws Exception{
        var a=owner();String cat=category(a),unreviewed=source(a,png(),false);
        send(a,post("/api/v1/expenses"),Map.of("documentId",unreviewed,"fields",fields(cat))).andExpect(status().isConflict());
        String doc=source(a);var invalid=fields(cat);invalid.put("lines",List.of(Map.of("description","Bad sum","net","99.00","tax","18.00")));
        send(a,post("/api/v1/expenses"),Map.of("documentId",doc,"fields",invalid)).andExpect(status().is(422));
        invalid.put("lines",List.of(Map.of("description","Too precise","net","100.001","tax","18.00")));
        send(a,post("/api/v1/expenses"),Map.of("documentId",doc,"fields",invalid)).andExpect(status().is(422));
        var e=create(a,cat,doc);assertEquals(e.path("id"),create(a,cat,doc).path("id"));assertEquals("118.00",e.path("total").asText());
        var equivalent=fields(cat);equivalent.put("lines",List.of(Map.of("description","Supplies","net","100","tax","18")));
        assertEquals(e.path("id"),node(send(a,post("/api/v1/expenses"),Map.of("documentId",doc,"fields",equivalent)).andExpect(status().isCreated())).path("id"));
        send(a,post("/api/v1/expenses"),Map.of("documentId",source(a),"fields",fields(cat),"total","1.00")).andExpect(status().isBadRequest());
        call(a,get("/api/v1/expenses/sources")).andExpect(jsonPath("$.totalElements").value(2));
    }
    @Test void expenseResourcesAreTenantAndOwnerScopedAndRolesAreEnforced()throws Exception{
        var a=owner();String cat=category(a);var employee=member(a,Role.EMPLOYEE);var coworker=member(a,Role.EMPLOYEE);var viewer=member(a,Role.VIEWER);var admin=member(a,Role.ADMIN);var foreign=owner();String eid=create(employee,cat).path("id").asText();
        for(var denied:List.of(coworker,foreign)){call(denied,get("/api/v1/expenses/"+eid)).andExpect(status().isNotFound());call(denied,get("/api/v1/expenses")).andExpect(jsonPath("$.totalElements").value(0));send(denied,post("/api/v1/expenses/"+eid+"/submit"),Map.of("version",0,"comment","Intrusion")).andExpect(status().isNotFound());}
        call(viewer,get("/api/v1/expenses/"+eid)).andExpect(status().isOk());send(a,put("/api/v1/expenses/"+eid),Map.of("fields",fields(cat),"version",0)).andExpect(status().isForbidden());
        for(var denied:List.of(viewer,admin)){send(denied,post("/api/v1/expenses"),Map.of("documentId",UUID.randomUUID(),"fields",fields(cat))).andExpect(status().isForbidden());send(denied,post("/api/v1/expense-departments"),Map.of("code","BAD","name","Denied")).andExpect(status().isForbidden());}
        call(admin,get("/api/v1/expenses")).andExpect(status().isForbidden());call(employee,get("/api/v1/expense-approvals")).andExpect(status().isForbidden());
        send(foreign,post("/api/v1/expenses"),Map.of("documentId",source(foreign),"fields",fields(cat))).andExpect(status().isNotFound());
    }
    @Test void sequentialAndParallelQuorumPreserveSnapshotsAndNeverPermitSelfApproval()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);var c=member(a,Role.APPROVER);var d=member(a,Role.ACCOUNTANT);String cat=category(a);
        policy(a,spec(List.of(stage("Parallel checks",2,a,b,c),stage("Final finance",1,d))));String id=create(a,cat).path("id").asText();action(a,id,"submit");
        assertEquals(3,detail(a,id).path("runs").get(0).path("tasks").size());
        String bt=task(b,id,1,b.user()).path("id").asText(),dt=task(d,id,2,d.user()).path("id").asText();
        vote(a,id,bt,"APPROVE",version(a,id)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SELF_APPROVAL_DENIED"));
        vote(d,id,dt,"APPROVE",version(d,id)).andExpect(status().isConflict());call(d,get("/api/v1/expense-approvals")).andExpect(jsonPath("$.totalElements").value(0));
        long old=version(b,id);vote(b,id,bt,"APPROVE",old).andExpect(status().isOk());assertTrue(version(b,id)>old);
        vote(c,id,task(c,id,1,c.user()).path("id").asText(),"APPROVE",old).andExpect(status().isConflict());
        vote(c,id,1,"APPROVE");assertEquals(2,detail(a,id).path("runs").get(0).path("currentStage").asInt());call(d,get("/api/v1/expense-approvals")).andExpect(jsonPath("$.totalElements").value(1));
        vote(d,id,2,"APPROVE");assertEquals("APPROVED",detail(a,id).path("expense").path("status").asText());
        send(a,put("/api/v1/expenses/"+id),Map.of("fields",fields(cat),"version",version(a,id))).andExpect(status().isConflict());
        assertEquals(3,detail(a,id).path("runs").get(0).path("votes").size());assertEquals("100.00",detail(a,id).path("runs").get(0).path("snapshot").path("subtotal").asText());
        call(a,get("/api/v1/expenses/summary")).andExpect(jsonPath("$.counts.APPROVED").value(1)).andExpect(jsonPath("$.totals[0].approved").value("118.00"));
    }
    @Test void missingAmbiguousAndConditionalPoliciesBlockOrSelectDeterministically()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String cat=category(a),id=create(a,cat).path("id").asText();
        send(a,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(a,id),"comment","No policy")).andExpect(status().is(422)).andExpect(jsonPath("$.code").value("APPROVAL_POLICY_MISSING"));
        var s=spec(List.of(stage("Review",1,b)));s.put("maximum","118.00");policy(a,s);
        send(a,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(a,id),"comment","Exclusive upper bound")).andExpect(status().is(422));
        s=spec(List.of(stage("Review",1,b)));s.put("minimum","118.00");s.put("categoryId",cat);var p=policy(a,s);policy(a,s);
        send(a,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(a,id),"comment","Tied policies")).andExpect(status().is(422)).andExpect(jsonPath("$.code").value("APPROVAL_POLICY_AMBIGUOUS"));
        s.put("priority",1);var preferred=policy(a,s);action(a,id,"submit");assertEquals(preferred.path("id"),detail(a,id).path("runs").get(0).path("policyId"));
        send(a,patch("/api/v1/expense-policies/"+p.path("id").asText()),Map.of("active",false,"version",99)).andExpect(status().isConflict());
    }
    @Test void revisionAndResubmissionNeverCarryOldVotesOrChangeSubmittedPolicy()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String cat=category(a);var s=spec(List.of(stage("Original review",1,b)));var p=policy(a,s);String id=create(a,cat).path("id").asText();action(a,id,"submit");
        s.put("name","New route");send(a,post("/api/v1/expense-policies"),Map.of("definition",s,"replacesId",p.path("id").asText(),"expectedVersion",p.path("version").asLong())).andExpect(status().isCreated());
        assertEquals("Standard expense route",detail(a,id).path("runs").get(0).path("policy").path("name").asText());vote(b,id,1,"REQUEST_INFO");
        assertEquals("CHANGES_REQUESTED",detail(a,id).path("expense").path("status").asText());var changed=fields(cat);changed.put("description","Added business context");send(a,put("/api/v1/expenses/"+id),Map.of("fields",changed,"version",version(a,id))).andExpect(status().isOk());action(a,id,"submit");
        var runs=detail(a,id).path("runs");assertEquals(2,runs.size());assertEquals(0,runs.get(0).path("votes").size());assertEquals("New route",runs.get(0).path("policy").path("name").asText());assertEquals("Stationery claim",runs.get(1).path("snapshot").path("description").asText());
        vote(b,id,1,"REJECT");send(a,put("/api/v1/expenses/"+id),Map.of("fields",changed,"version",version(a,id))).andExpect(status().isOk());action(a,id,"submit");vote(b,id,1,"APPROVE");assertEquals(3,detail(a,id).path("runs").size());
        send(a,patch("/api/v1/expense-policies/"+p.path("id").asText()),Map.of("active",true,"version",1)).andExpect(status().isConflict());
    }
    @Test void delegationRevocationAndMembershipChangesRecheckAuthority()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);var c=member(a,Role.ACCOUNTANT);var employee=member(a,Role.EMPLOYEE);String cat=category(a);policy(a,spec(List.of(stage("Named review",1,b))));String id=create(a,cat).path("id").asText();action(a,id,"submit");String tid=task(b,id,1,b.user()).path("id").asText();
        delegate(b,id,tid,a.user()).andExpect(status().is(422));delegate(b,id,tid,employee.user()).andExpect(status().is(422));delegate(b,id,tid,c.user()).andExpect(status().isOk());
        vote(b,id,tid,"APPROVE",version(b,id)).andExpect(status().isForbidden());call(c,get("/api/v1/expense-approvals")).andExpect(jsonPath("$.totalElements").value(1));delegate(b,id,tid,null).andExpect(status().isOk());vote(c,id,tid,"APPROVE",version(c,id)).andExpect(status().isForbidden());
        delegate(b,id,tid,c.user()).andExpect(status().isOk());var m=members.findByTenantIdAndUserId(c.tenant(),c.user()).orElseThrow();m.setRole(Role.EMPLOYEE);members.saveAndFlush(m);vote(c,id,tid,"APPROVE",version(a,id)).andExpect(status().isForbidden());delegate(b,id,tid,null).andExpect(status().isOk());vote(b,id,1,"APPROVE");
    }
    @Test void invalidPoliciesInactiveDimensionsAndUnavailableQuorumFailClosed()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String cat=category(a);var s=spec(List.of(stage("Not enough",2,b)));send(a,post("/api/v1/expense-policies"),Map.of("definition",s)).andExpect(status().is(422));
        s=spec(List.of(Map.of("name","Employees cannot approve","role","EMPLOYEE","userIds",List.of(),"requiredVotes",1)));send(a,post("/api/v1/expense-policies"),Map.of("definition",s)).andExpect(status().is(422));
        policy(a,spec(List.of(stage("Owner only",1,a))));String id=create(a,cat).path("id").asText();send(a,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(a,id),"comment","No self approval")).andExpect(status().is(422));
        send(a,patch("/api/v1/expense-categories/"+cat),Map.of("name","Office supplies","active",false,"version",0)).andExpect(status().isOk());send(a,put("/api/v1/expenses/"+id),Map.of("fields",fields(cat),"version",version(a,id))).andExpect(status().isConflict());
    }
    @Test void withdrawalReopenAndDuplicateSourcePreventDoubleClaims()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String cat=category(a);policy(a,spec(List.of(stage("Review",1,b))));byte[] data=png();String one=create(a,cat,source(a,data,true)).path("id").asText(),two=create(a,cat,source(a,data,true)).path("id").asText();action(a,one,"submit");
        send(a,post("/api/v1/expenses/"+two+"/submit"),Map.of("version",version(a,two),"comment","Duplicate source")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_EXPENSE_SOURCE"));
        String old=task(b,one,1,b.user()).path("id").asText();action(a,one,"cancel");vote(b,one,old,"APPROVE",version(b,one)).andExpect(status().isConflict());action(a,one,"reopen");action(a,two,"submit");assertTrue(detail(a,one).path("expense").path("duplicateActiveClaim").asBoolean());
    }
    @Test void concurrentParallelVotesRequireRefreshAndRecordExactlyOneDecisionEach()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);var c=member(a,Role.APPROVER);String cat=category(a);policy(a,spec(List.of(stage("Both reviewers",2,b,c))));String id=create(a,cat).path("id").asText();action(a,id,"submit");long v=version(a,id);String bt=task(b,id,1,b.user()).path("id").asText(),ct=task(c,id,1,c.user()).path("id").asText();var gate=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try{var f=pool.submit(()->{gate.await();return vote(b,id,bt,"APPROVE",v).andReturn().getResponse().getStatus();});var g=pool.submit(()->{gate.await();return vote(c,id,ct,"APPROVE",v).andReturn().getResponse().getStatus();});gate.countDown();var statuses=List.of(f.get(20,TimeUnit.SECONDS),g.get(20,TimeUnit.SECONDS));assertTrue(statuses.contains(200));assertTrue(statuses.contains(409));var d=detail(a,id);assertEquals(1,d.path("runs").get(0).path("votes").size());Actor remaining=d.path("runs").get(0).path("votes").get(0).path("actorId").asText().equals(b.user())?c:b;vote(remaining,id,1,"APPROVE");assertEquals("APPROVED",detail(a,id).path("expense").path("status").asText());}finally{pool.shutdownNow();}
    }
    @Test void concurrentDuplicateSubmissionsAllowExactlyOneActiveClaim()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String cat=category(a);policy(a,spec(List.of(stage("Review",1,b))));byte[] bytes=png();String one=create(a,cat,source(a,bytes,true)).path("id").asText(),two=create(a,cat,source(a,bytes,true)).path("id").asText();
        var gate=new CountDownLatch(1);try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
            Callable<Integer> first=()->{gate.await();return send(a,post("/api/v1/expenses/"+one+"/submit"),Map.of("version",0,"comment","First duplicate")).andReturn().getResponse().getStatus();};
            Callable<Integer> second=()->{gate.await();return send(a,post("/api/v1/expenses/"+two+"/submit"),Map.of("version",0,"comment","Second duplicate")).andReturn().getResponse().getStatus();};
            var f=pool.submit(first);var g=pool.submit(second);gate.countDown();var statuses=List.of(f.get(20,TimeUnit.SECONDS),g.get(20,TimeUnit.SECONDS));assertTrue(statuses.contains(200));assertTrue(statuses.contains(409));
        }
        call(a,get("/api/v1/expenses/summary")).andExpect(jsonPath("$.counts.SUBMITTED").value(1)).andExpect(jsonPath("$.counts.DRAFT").value(1));
    }
    @Test void departmentCurrencyDatesAndForeignPolicyResourcesAreValidated()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);var foreign=owner();String cat=category(a),dept=id(send(a,post("/api/v1/expense-departments"),Map.of("code","OPS","name","Operations")).andExpect(status().isCreated()));String id=create(a,cat).path("id").asText();
        var s=spec(List.of(stage("Dept only",1,b)));s.put("departmentId",dept);var p=policy(a,s);
        var usd=spec(List.of(stage("Currency mismatch",1,b)));usd.put("currency","USD");policy(a,usd);
        var future=spec(List.of(stage("Future route",1,b)));future.put("validFrom",LocalDate.now(ZoneOffset.UTC).plusDays(1).toString());policy(a,future);
        send(a,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(a,id),"comment","No matching department")).andExpect(status().is(422));
        var changed=fields(cat);changed.put("departmentId",dept);send(a,put("/api/v1/expenses/"+id),Map.of("fields",changed,"version",version(a,id))).andExpect(status().isOk());action(a,id,"submit");assertEquals(p.path("id"),detail(a,id).path("runs").get(0).path("policyId"));
        send(foreign,patch("/api/v1/expense-policies/"+p.path("id").asText()),Map.of("active",false,"version",0)).andExpect(status().isNotFound());send(foreign,patch("/api/v1/expense-departments/"+dept),Map.of("name","Bad","active",false,"version",0)).andExpect(status().isNotFound());
        var slot=task(b,id,1,b.user());vote(foreign,id,slot.path("id").asText(),"APPROVE",version(a,id)).andExpect(status().isNotFound());
    }
    @Test void roleDelegationCannotDuplicateSlotsAndSuspendedApproversCannotVote()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);var c=member(a,Role.APPROVER);var d=member(a,Role.ACCOUNTANT);String cat=category(a);
        policy(a,spec(List.of(Map.of("name","Role quorum","role","APPROVER","userIds",List.of(),"requiredVotes",2))));String id=create(a,cat).path("id").asText();action(a,id,"submit");String tid=task(b,id,1,b.user()).path("id").asText();
        delegate(b,id,tid,c.user()).andExpect(status().is(422));delegate(b,id,tid,d.user()).andExpect(status().is(422));var m=members.findByTenantIdAndUserId(b.tenant(),b.user()).orElseThrow();m.setStatus(MembershipStatus.SUSPENDED);members.saveAndFlush(m);vote(b,id,tid,"APPROVE",version(a,id)).andExpect(status().isForbidden());
        String ct=task(c,id,1,c.user()).path("id").asText();var t=tasks.findById(ct).orElseThrow();t.setNextReminderAt(Instant.now().minusSeconds(10));tasks.saveAndFlush(t);action(a,id,"cancel");reminders.sendDue();assertEquals(0,tasks.findById(ct).orElseThrow().getRemindersSent());
    }
    @Test void remindersAreBoundedAndNotificationsArePrivateAndReadIdempotently()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);var c=member(a,Role.APPROVER);String cat=category(a);policy(a,spec(List.of(stage("Review",1,b))));String id=create(a,cat).path("id").asText();action(a,id,"submit");String tid=task(b,id,1,b.user()).path("id").asText();
        for(int i=0;i<3;i++){var t=tasks.findById(tid).orElseThrow();t.setNextReminderAt(Instant.now().minusSeconds(60));tasks.saveAndFlush(t);reminders.sendDue();reminders.sendDue();}assertEquals(2,tasks.findById(tid).orElseThrow().getRemindersSent());
        var list=node(call(b,get("/api/v1/expense-notifications")));assertEquals(3,list.path("totalElements").asInt());String nid=list.path("content").get(0).path("id").asText();call(c,post("/api/v1/expense-notifications/"+nid+"/read")).andExpect(status().isNotFound());call(b,post("/api/v1/expense-notifications/"+nid+"/read")).andExpect(status().isNoContent());call(b,post("/api/v1/expense-notifications/"+nid+"/read")).andExpect(status().isNoContent());
        vote(b,id,1,"APPROVE");reminders.sendDue();assertEquals(3,node(call(b,get("/api/v1/expense-notifications"))).path("totalElements").asInt());call(a,get("/api/v1/expense-notifications")).andExpect(jsonPath("$.totalElements").value(1));
    }
}


