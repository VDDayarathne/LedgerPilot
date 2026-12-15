package com.ledgerpilot.ledgerpilot_backend;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import com.ledgerpilot.ledgerpilot_backend.expenses.application.*;
import com.ledgerpilot.ledgerpilot_backend.expenses.persistence.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.domain.MembershipStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class NotificationAutomationIntegrationTests extends ExpenseTestFixture {
    @Autowired NotificationDispatchRepository dispatches;
    Map<String,Object> definition(String event,String body){return new LinkedHashMap<>(Map.of("event",event,"enabled",true,"body",body));}
    tools.jackson.databind.JsonNode publish(Actor a,Map<String,Object> d,int revision)throws Exception{return node(send(a,post("/api/v1/notification-settings/templates"),Map.of("definition",d,"expectedRevision",revision,"reason","Synthetic local notification configuration")).andExpect(status().isCreated()));}
    String claim(Actor owner,Actor approver)throws Exception{String cat=category(owner);policy(owner,spec(List.of(stage("Check",1,approver))));return create(owner,cat).path("id").asText();}
    @Test void templatesRenderRealExactValuesAndMessagesKeepTheirOriginalRevision()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String id=claim(a,b);var d=definition("ASSIGNED","Review {{expenseReference}}: {{merchant}} {{currency}} {{total}} ({{status}})");var rev1=publish(a,d,0);
        var before=node(send(a,post("/api/v1/notification-settings/preview"),Map.of("definition",d,"expenseId",id)).andExpect(status().isOk()));assertTrue(before.path("wouldNotify").asBoolean());assertTrue(before.path("message").asText().contains("Test Store LKR 118.00"));call(b,get("/api/v1/expense-notifications")).andExpect(jsonPath("$.totalElements").value(0));
        action(a,id,"submit");var list=node(call(b,get("/api/v1/expense-notifications")));var notification=list.path("content").get(0);assertEquals(rev1.path("id"),notification.path("templateRevisionId"));assertTrue(notification.path("message").asText().contains("118.00 (SUBMITTED)"));
        d.put("body","Updated for future events");publish(a,d,1);assertEquals(notification,node(call(b,get("/api/v1/expense-notifications"))).path("content").get(0));
        vote(b,id,1,"APPROVE");call(a,get("/api/v1/expense-notifications")).andExpect(jsonPath("$.content[0].message").value("Your expense completed its approval workflow."));call(a,get("/api/v1/notification-settings/templates").param("event","ASSIGNED")).andExpect(jsonPath("$.totalElements").value(2));
        call(a,get("/api/v1/notification-settings/deliveries")).andExpect(jsonPath("$.totalElements").value(2));
    }
    @Test void conditionalRulesUseExactTotalsAndDisabledRulesNeverBlockOrReplayWorkflowActions()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String id=claim(a,b);var d=definition("ASSIGNED","Conditional {{total}}");d.put("conditions",Map.of("mode","ALL","conditions",List.of(Map.of("fact","total","operator","GT","value","118.0000"))));publish(a,d,0);
        send(a,post("/api/v1/notification-settings/preview"),Map.of("definition",d,"expenseId",id)).andExpect(jsonPath("$.conditionsMatch").value(false));action(a,id,"submit");call(b,get("/api/v1/expense-notifications")).andExpect(jsonPath("$.totalElements").value(0));assertEquals(1,dispatches.findByTenantIdOrderByCreatedAtDescIdDesc(a.tenant(),org.springframework.data.domain.PageRequest.of(0,10)).getTotalElements());
        call(a,get("/api/v1/notification-settings/deliveries")).andExpect(jsonPath("$.content[0].outcome").value("CONDITION_NOT_MET"));
        var approved=definition("APPROVED","This is disabled");approved.put("enabled",false);publish(a,approved,0);vote(b,id,1,"APPROVE");assertEquals("APPROVED",detail(a,id).path("expense").path("status").asText());call(a,get("/api/v1/expense-notifications")).andExpect(jsonPath("$.totalElements").value(0));
        approved.put("enabled",true);publish(a,approved,1);call(a,get("/api/v1/expense-notifications")).andExpect(jsonPath("$.totalElements").value(0));call(a,get("/api/v1/notification-settings/deliveries")).andExpect(jsonPath("$.content[0].outcome").value("DISABLED"));
    }
    @Test void settingsPreviewHistoryAndConditionsAreTenantAndRoleScoped()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);var other=owner();String id=claim(a,b);var d=definition("ASSIGNED","Private template");publish(a,d,0);
        call(other,get("/api/v1/notification-settings/templates").param("event","ASSIGNED")).andExpect(jsonPath("$.totalElements").value(0));send(other,post("/api/v1/notification-settings/preview"),Map.of("definition",d,"expenseId",id)).andExpect(status().isNotFound());
        String category=detail(a,id).path("expense").path("categoryId").asText();d.put("conditions",Map.of("mode","ALL","conditions",List.of(Map.of("fact","categoryId","operator","EQ","value",category))));send(other,post("/api/v1/notification-settings/templates"),Map.of("definition",d,"expectedRevision",0,"reason","Cross tenant category")).andExpect(status().isNotFound());d.remove("conditions");
        for(var role:List.of(Role.ADMIN,Role.APPROVER,Role.EMPLOYEE,Role.VIEWER)){var user=member(a,role);call(user,get("/api/v1/notification-settings")).andExpect(status().isForbidden());call(user,get("/api/v1/notification-settings/deliveries")).andExpect(status().isForbidden());send(user,post("/api/v1/notification-settings/templates"),Map.of("definition",d,"expectedRevision",1,"reason","Denied")).andExpect(status().isForbidden());send(user,post("/api/v1/notification-settings/preview"),Map.of("definition",d,"expenseId",id)).andExpect(status().isForbidden());}
        call(member(a,Role.ACCOUNTANT),get("/api/v1/notification-settings")).andExpect(status().isOk());
    }
    @Test void invalidVariablesExpressionsHtmlOversizedMessagesAndStalePublicationsFail()throws Exception{
        var a=owner();for(String body:List.of("{{password}}","{{total + 1}}","{{merchant}","<script>alert(1)</script>","{{merchant}}".repeat(7))){var d=definition("ASSIGNED",body);send(a,post("/api/v1/notification-settings/templates"),Map.of("definition",d,"expectedRevision",0,"reason","Reject invalid")).andExpect(status().isUnprocessableEntity());}
        var d=definition("ASSIGNED","Plain text");d.put("recipientId",a.user());send(a,post("/api/v1/notification-settings/templates"),Map.of("definition",d,"expectedRevision",0,"reason","No recipient override")).andExpect(status().isBadRequest());d.remove("recipientId");publish(a,d,0);send(a,post("/api/v1/notification-settings/templates"),Map.of("definition",d,"expectedRevision",0,"reason","Stale")).andExpect(status().isConflict());
    }
    @Test void remindersUseConfiguredTemplatesAndPolicyLimitsAndStopAfterCancellation()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String id=claim(a,b);publish(a,definition("REMINDER","Still waiting: {{expenseReference}} {{total}}"),0);action(a,id,"submit");String tid=task(b,id,1,b.user()).path("id").asText();
        for(int i=0;i<3;i++){var t=tasks.findById(tid).orElseThrow();t.setNextReminderAt(Instant.now().minusSeconds(60));tasks.saveAndFlush(t);reminders.sendDue();reminders.sendDue();}
        assertEquals(2,tasks.findById(tid).orElseThrow().getRemindersSent());var list=node(call(b,get("/api/v1/expense-notifications")));assertEquals(3,list.path("totalElements").asInt());assertTrue(list.path("content").get(0).path("message").asText().startsWith("Still waiting:"));action(a,id,"cancel");reminders.sendDue();assertEquals(3,node(call(b,get("/api/v1/expense-notifications"))).path("totalElements").asInt());
    }
    @Test void losingExpenseAccessHidesEarlierNotificationsAndUnreadCounts()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String id=claim(a,b);action(a,id,"submit");var n=node(call(b,get("/api/v1/expense-notifications"))).path("content").get(0);String nid=n.path("id").asText();
        var membership=members.findByTenantIdAndUserId(a.tenant(),b.user()).orElseThrow();membership.setRole(Role.EMPLOYEE);membership=members.saveAndFlush(membership);
        call(b,get("/api/v1/expense-notifications")).andExpect(jsonPath("$.totalElements").value(0));call(b,get("/api/v1/expenses/summary")).andExpect(jsonPath("$.unreadNotifications").value(0));call(b,post("/api/v1/expense-notifications/"+nid+"/read")).andExpect(status().isNotFound());
        membership.setStatus(MembershipStatus.SUSPENDED);members.saveAndFlush(membership);call(b,get("/api/v1/expense-notifications")).andExpect(status().isForbidden());
    }
    @Test void concurrentPublicationHasOneWinnerAndConcurrentReminderScansDoNotDuplicate()throws Exception{
        var a=owner();var b=member(a,Role.APPROVER);String id=claim(a,b);action(a,id,"submit");var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try{var d=definition("REMINDER","Concurrent template");var gate=new java.util.concurrent.CountDownLatch(1);var x=pool.submit(()->{gate.await();return send(a,post("/api/v1/notification-settings/templates"),Map.of("definition",d,"expectedRevision",0,"reason","Concurrent A")).andReturn().getResponse().getStatus();});var y=pool.submit(()->{gate.await();return send(a,post("/api/v1/notification-settings/templates"),Map.of("definition",d,"expectedRevision",0,"reason","Concurrent B")).andReturn().getResponse().getStatus();});gate.countDown();var codes=new ArrayList<>(List.of(x.get(),y.get()));Collections.sort(codes);assertEquals(List.of(201,409),codes);
            String tid=task(b,id,1,b.user()).path("id").asText();var t=tasks.findById(tid).orElseThrow();t.setNextReminderAt(Instant.now().minusSeconds(60));tasks.saveAndFlush(t);var r=pool.submit(()->reminders.sendDue());var s=pool.submit(()->reminders.sendDue());r.get();s.get();assertEquals(1,tasks.findById(tid).orElseThrow().getRemindersSent());assertEquals(2,node(call(b,get("/api/v1/expense-notifications"))).path("totalElements").asInt());
        }finally{pool.shutdownNow();}
    }
}
