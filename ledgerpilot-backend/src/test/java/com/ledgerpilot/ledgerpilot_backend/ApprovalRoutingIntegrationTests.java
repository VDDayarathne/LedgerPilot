package com.ledgerpilot.ledgerpilot_backend;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ApprovalRoutingIntegrationTests extends ExpenseTestFixture {
    Map<String,Object> group(String mode,String fact,String operator,String value){return Map.of("mode",mode,"conditions",List.of(Map.of("fact",fact,"operator",operator,"value",value)));}
    Map<String,Object> voting(String name,String method,Actor... people){var s=new LinkedHashMap<>(stage(name,1,people));s.put("voting",method);return s;}
    Map<String,Object> context(Actor submitter,String cat,String total){return new LinkedHashMap<>(Map.of("submitterId",submitter.user(),"categoryId",cat,"currency","LKR","total",total));}
    @Test void conditionalAnyAndAllStagesFreezeAssignmentsAndRequireEveryFrozenVote()throws Exception{
        var actor=owner();var a=member(actor,Role.APPROVER);var b=member(actor,Role.APPROVER);String cat=category(actor);
        var extra=voting("Additional all-approver review","ALL",a,b);extra.put("conditions",group("ALL","total","GTE","100"));var original=policy(actor,spec(List.of(voting("Initial any-one review","ANY",a,b),extra)));
        String id=create(actor,cat).path("id").asText();var preview=node(call(actor,get("/api/v1/expenses/"+id+"/workflow-preview")).andExpect(status().isOk()));assertTrue(preview.path("ready").asBoolean());assertEquals(2,preview.path("stages").get(1).path("requiredVotes").asInt());assertEquals(0,detail(actor,id).path("runs").size());
        action(actor,id,"submit");var before=detail(actor,id).path("runs").get(0);assertEquals(2,before.path("policy").path("stages").get(1).path("requiredVotes").asInt());
        var revised=spec(List.of(voting("Replacement route","ANY",b)));send(actor,post("/api/v1/expense-policies"),Map.of("definition",revised,"replacesId",original.path("id").asText(),"expectedVersion",original.path("version").asLong())).andExpect(status().isCreated());
        vote(a,id,1,"APPROVE");assertEquals(2,detail(actor,id).path("runs").get(0).path("currentStage").asInt());vote(a,id,2,"APPROVE");assertEquals("SUBMITTED",detail(actor,id).path("expense").path("status").asText());vote(b,id,2,"APPROVE");
        var after=detail(actor,id).path("runs").get(0);assertEquals("APPROVED",after.path("status").asText());assertEquals(before.path("routing"),after.path("routing"));assertEquals(original.path("id").asText(),after.path("policyId").asText());
    }
    @Test void skippedStagesCreateNoTasksAndExecutionOrdinalsRemainContiguous()throws Exception{
        var actor=owner();var a=member(actor,Role.APPROVER);String cat=category(actor);var skipped=voting("Skip high-value director","ANY",a);skipped.put("conditions",group("ALL","total","GT","50000"));policy(actor,spec(List.of(skipped,voting("Always finance","ANY",a))));
        String id=create(actor,cat).path("id").asText();action(actor,id,"submit");var run=detail(actor,id).path("runs").get(0);assertEquals(1,run.path("tasks").size());assertEquals("Always finance",run.path("policy").path("stages").get(0).path("name").asText());assertFalse(run.path("routing").path("stages").get(0).path("included").asBoolean());assertEquals(1,run.path("routing").path("stages").get(1).path("executionStage").asInt());vote(a,id,1,"APPROVE");assertEquals("APPROVED",detail(actor,id).path("expense").path("status").asText());
    }
    @Test void previewUsesSamePriorityAndConditionsAsSubmissionAndMutatesNothing()throws Exception{
        var actor=owner();var a=member(actor,Role.APPROVER);String cat=category(actor);var fallback=spec(List.of(voting("Fallback","ANY",a)));fallback.put("priority",100);var existing=policy(actor,fallback);
        var candidate=spec(List.of(voting("Conditional route","ANY",a)));candidate.put("name","Conditional route");candidate.put("priority",10);candidate.put("conditions",group("ANY","total","GT","117.99"));
        var cmd=Map.of("context",context(actor,cat,"118.00"),"candidate",Map.of("definition",candidate));send(actor,post("/api/v1/expense-policies/preview"),cmd).andExpect(status().isOk()).andExpect(jsonPath("$.policyId").value("candidate")).andExpect(jsonPath("$.ready").value(true));call(actor,get("/api/v1/expense-policies")).andExpect(jsonPath("$.totalElements").value(1));
        var low=node(send(actor,post("/api/v1/expense-policies/preview"),Map.of("context",context(actor,cat,"117.99"),"candidate",Map.of("definition",candidate))).andExpect(status().isOk()));assertEquals(existing.path("id").asText(),low.path("policyId").asText());
        var published=policy(actor,candidate);String id=create(actor,cat).path("id").asText();var p=node(call(actor,get("/api/v1/expenses/"+id+"/workflow-preview")));action(actor,id,"submit");assertEquals(p,detail(actor,id).path("runs").get(0).path("routing"));assertEquals(published.path("id").asText(),p.path("policyId").asText());
    }
    @Test void ambiguousOrMissingRoutesAndUnavailableSelfApprovalQuorumNeverCreateAttempts()throws Exception{
        var actor=owner();var a=member(actor,Role.APPROVER);String cat=category(actor);String id=create(actor,cat).path("id").asText();call(actor,get("/api/v1/expenses/"+id+"/workflow-preview")).andExpect(jsonPath("$.code").value("APPROVAL_POLICY_MISSING"));
        policy(actor,spec(List.of(voting("One","ANY",a))));policy(actor,spec(List.of(voting("Two","ANY",a))));call(actor,get("/api/v1/expenses/"+id+"/workflow-preview")).andExpect(jsonPath("$.code").value("APPROVAL_POLICY_AMBIGUOUS"));send(actor,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(actor,id),"comment","Tie must block")).andExpect(status().isUnprocessableEntity());assertEquals(0,detail(actor,id).path("runs").size());
        var self=owner();String selfCat=category(self);policy(self,spec(List.of(voting("Only self","ALL",self))));String selfId=create(self,selfCat).path("id").asText();call(self,get("/api/v1/expenses/"+selfId+"/workflow-preview")).andExpect(jsonPath("$.ready").value(false)).andExpect(jsonPath("$.stages[0].approvers.length()").value(0));send(self,post("/api/v1/expenses/"+selfId+"/submit"),Map.of("version",version(self,selfId),"comment","No self approval")).andExpect(status().isUnprocessableEntity());
    }
    @Test void previewAndConditionalReferencesRespectRolesAndTenantIsolation()throws Exception{
        var actor=owner();var outsider=owner();var employee=member(actor,Role.EMPLOYEE);var a=member(actor,Role.APPROVER);String cat=category(actor);String foreign=category(outsider);String expense=create(actor,cat).path("id").asText();
        send(employee,post("/api/v1/expense-policies/preview"),Map.of("context",context(employee,cat,"118"))).andExpect(status().isForbidden());call(employee,get("/api/v1/expenses/"+expense+"/workflow-preview")).andExpect(status().isNotFound());call(outsider,get("/api/v1/expenses/"+expense+"/workflow-preview")).andExpect(status().isNotFound());
        var c=context(actor,foreign,"118");send(actor,post("/api/v1/expense-policies/preview"),Map.of("context",c)).andExpect(status().isNotFound());c=context(outsider,cat,"118");send(actor,post("/api/v1/expense-policies/preview"),Map.of("context",c)).andExpect(status().isNotFound());
        var s=spec(List.of(voting("Named foreign","ANY",outsider)));send(actor,post("/api/v1/expense-policies"),Map.of("definition",s)).andExpect(status().isUnprocessableEntity());s=spec(List.of(voting("Scoped condition","ANY",a)));s.put("conditions",group("ALL","categoryId","EQ",foreign));send(actor,post("/api/v1/expense-policies"),Map.of("definition",s)).andExpect(status().isNotFound());
    }
    @Test void unsafeRulesAndAllConditionalRoutesAreRejectedAndRevisionPreviewDoesNotCompeteWithItself()throws Exception{
        var actor=owner();var a=member(actor,Role.APPROVER);String cat=category(actor);var stage=voting("Conditional","ANY",a);stage.put("conditions",group("ALL","total","GT","500"));send(actor,post("/api/v1/expense-policies"),Map.of("definition",spec(List.of(stage)))).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("APPROVAL_BASE_STAGE_REQUIRED"));
        var invalid=spec(List.of(voting("Review","ANY",a)));invalid.put("conditions",group("ALL","script","EQ","alert(1)"));send(actor,post("/api/v1/expense-policies"),Map.of("definition",invalid)).andExpect(status().isUnprocessableEntity());
        var original=policy(actor,spec(List.of(voting("Review","ANY",a))));send(actor,post("/api/v1/expense-policies/preview"),Map.of("context",context(actor,cat,"118"),"candidate",Map.of("definition",spec(List.of(voting("Revised","ANY",a))),"replacesId",original.path("id").asText(),"expectedVersion",0))).andExpect(status().isOk()).andExpect(jsonPath("$.ready").value(true)).andExpect(jsonPath("$.matches.length()").value(1));
        send(actor,post("/api/v1/expense-policies/preview"),Map.of("context",context(actor,cat,"118.001"))).andExpect(status().isUnprocessableEntity());
    }
}
