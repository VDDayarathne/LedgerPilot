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
class ExpenseFormsIntegrationTests extends ExpenseTestFixture {
    Map<String,Object> field(String key,String type){var f=new LinkedHashMap<String,Object>();f.put("key",key);f.put("label",key);f.put("description","Synthetic field");f.put("type",type);f.put("required",false);return f;}
    Map<String,Object> condition(String mode,Map<String,String>... conditions){return Map.of("mode",mode,"conditions",List.of(conditions));}
    Map<String,String> compare(String fact,String op,String value){return Map.of("fact",fact,"operator",op,"value",value);}
    Map<String,Object> definition(Map<String,Object>... fields){return Map.of("name","Synthetic expense form","fields",List.of(fields));}
    String form(Actor actor,Map<String,Object> definition)throws Exception{String id=id(send(actor,post("/api/v1/expense-forms"),Map.of("definition",definition,"reason","Synthetic form test")).andExpect(status().isCreated()));send(actor,post("/api/v1/expense-forms/"+id+"/publish"),Map.of("version",0)).andExpect(status().isOk());return id;}
    Map<String,Object> values(String cat,String form,Map<String,String> answers){var f=fields(cat);if(form!=null)f.put("formRevisionId",form);f.put("customValues",answers);return f;}
    String claim(Actor actor,String cat,String form,Map<String,String> answers)throws Exception{return id(send(actor,post("/api/v1/expenses"),Map.of("documentId",source(actor),"fields",values(cat,form,answers))).andExpect(status().isCreated()));}
    void edit(Actor actor,String id,Map<String,Object> fields)throws Exception{send(actor,put("/api/v1/expenses/"+id),Map.of("version",version(actor,id),"fields",fields)).andExpect(status().isOk());}
    @Test void requiredConditionalFieldBlocksSubmissionButAllowsDraftAndFullApprovalRetainsEvidence()throws Exception{
        var actor=owner();var approver=member(actor,Role.APPROVER);String cat=category(actor);policy(actor,spec(List.of(stage("Review",1,approver))));
        var f=field("project_code","TEXT");f.put("requiredWhen",condition("ALL",compare("categoryId","EQ",cat),compare("total","GT","100")));String form=form(actor,definition(f));
        String id=claim(actor,cat,form,Map.of());send(actor,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(actor,id),"comment","Attempt missing field")).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.fields.project_code").exists());
        assertEquals("DRAFT",detail(actor,id).path("expense").path("status").asText());assertEquals(0,detail(actor,id).path("runs").size());
        edit(actor,id,values(cat,form,Map.of("project_code","TRAVEL-26")));action(actor,id,"submit");
        var next=field("new_requirement","TEXT");next.put("required",true);form(actor,definition(next));vote(approver,id,1,"APPROVE");
        var saved=detail(actor,id);assertEquals("APPROVED",saved.path("expense").path("status").asText());var evidence=saved.path("runs").get(0).path("snapshot").path("customForm");assertEquals(form,evidence.path("revisionId").asText());assertEquals("TRAVEL-26",evidence.path("values").path("project_code").asText());assertTrue(evidence.path("validation").path("valid").asBoolean());
    }
    @Test void draftMustExplicitlyAdoptCurrentPublicationAndHistoryIsPreserved()throws Exception{
        var actor=owner();String cat=category(actor);String old=form(actor,definition(field("old_key","TEXT")));String id=claim(actor,cat,old,Map.of("old_key","Historical"));String next=form(actor,definition(field("new_key","TEXT")));
        send(actor,put("/api/v1/expenses/"+id),Map.of("version",version(actor,id),"fields",values(cat,old,Map.of("old_key","Attempt")))).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EXPENSE_FORM_CHANGED"));
        send(actor,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(actor,id),"comment","Stale form")).andExpect(status().isConflict());
        edit(actor,id,values(cat,next,Map.of("new_key","Current")));var result=detail(actor,id);assertEquals(next,result.path("expense").path("customForm").path("revisionId").asText());assertTrue(result.path("history").toString().contains("Historical"));
    }
    @Test void unauthorizedAndForeignDefinitionsAndExpenseValuesAreRejected()throws Exception{
        var actor=owner();var other=owner();var employee=member(actor,Role.EMPLOYEE);String cat=category(actor);String foreign=form(other,definition(field("note","TEXT")));
        send(employee,post("/api/v1/expense-forms"),Map.of("definition",definition(),"reason","Denied")).andExpect(status().isForbidden());call(employee,get("/api/v1/expense-forms")).andExpect(status().isForbidden());
        send(actor,post("/api/v1/expense-forms/"+foreign+"/publish"),Map.of("version",0)).andExpect(status().isNotFound());call(employee,get("/api/v1/expense-forms/current")).andExpect(jsonPath("$.form").doesNotExist());
        send(actor,post("/api/v1/expenses"),Map.of("documentId",source(actor),"fields",values(cat,foreign,Map.of("note","Foreign")))).andExpect(status().isConflict());
        var f=field("code","TEXT");f.put("requiredWhen",condition("ALL",compare("categoryId","EQ",category(other))));send(actor,post("/api/v1/expense-forms"),Map.of("definition",definition(f),"reason","Foreign indirect reference")).andExpect(status().isNotFound());
    }
    @Test void typedMetadataRejectsInvalidValuesBoundsUnknownKeysAndNulls()throws Exception{
        var actor=owner();String cat=category(actor);var n=field("distance","DECIMAL");n.put("minimum","0.0001");n.put("maximum","99999999999999.9999");var d=field("date","DATE");var select=field("kind","SELECT");select.put("options",List.of("Business","Personal"));var checkbox=field("confirmed","CHECKBOX");String f=form(actor,definition(n,d,select,checkbox));
        for(var bad:List.of(Map.of("distance","1e5"),Map.of("distance","0"),Map.of("distance","0.12345"),Map.of("date","2026-02-30"),Map.of("kind","Other"),Map.of("confirmed","yes"),Map.of("script","alert(1)"))){send(actor,post("/api/v1/expenses"),Map.of("documentId",source(actor),"fields",values(cat,f,bad))).andExpect(status().isUnprocessableEntity());}
        var nulls=new HashMap<String,String>();nulls.put("distance",null);send(actor,post("/api/v1/expenses"),Map.of("documentId",source(actor),"fields",values(cat,f,nulls))).andExpect(status().isBadRequest());
        String id=claim(actor,cat,f,Map.of("distance","99999999999999.9999","date","2026-12-15","kind","Business","confirmed","false"));assertEquals("99999999999999.9999",detail(actor,id).path("expense").path("customForm").path("values").path("distance").asText());
    }
    @Test void backendPreviewExplainsVisibilityAndAllAnyConditionsWithoutMutation()throws Exception{
        var actor=owner();String cat=category(actor);var f=field("reason","TEXT");f.put("required",true);f.put("visibleWhen",condition("ANY",compare("currency","EQ","USD"),compare("total","GTE","50000.0001")));
        var definition=definition(f);send(actor,post("/api/v1/expense-forms/preview"),Map.of("definition",definition,"context",Map.of("categoryId",cat,"currency","LKR","total","50000"),"values",Map.of())).andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true)).andExpect(jsonPath("$.fields[0].visible").value(false));
        send(actor,post("/api/v1/expense-forms/preview"),Map.of("definition",definition,"context",Map.of("currency","LKR","total","50000.0001"),"values",Map.of())).andExpect(jsonPath("$.valid").value(false)).andExpect(jsonPath("$.fields[0].required").value(true)).andExpect(jsonPath("$.errors.reason").exists());
        call(actor,get("/api/v1/expense-forms")).andExpect(jsonPath("$.totalElements").value(0));
    }
    @Test void definitionValidationRejectsDuplicateKeysScriptsInvalidOperatorsAndRanges()throws Exception{
        var actor=owner();var good=field("code","TEXT");send(actor,post("/api/v1/expense-forms"),Map.of("definition",definition(good,good),"reason","Duplicate")).andExpect(status().isUnprocessableEntity());
        var bad=field("code","SCRIPT");send(actor,post("/api/v1/expense-forms"),Map.of("definition",definition(bad),"reason","Script")).andExpect(status().isUnprocessableEntity());
        bad=field("code","TEXT");bad.put("requiredWhen",condition("ALL",compare("sql","EQ","select *")));send(actor,post("/api/v1/expense-forms"),Map.of("definition",definition(bad),"reason","SQL fact")).andExpect(status().isUnprocessableEntity());
        bad=field("amount","DECIMAL");bad.put("minimum","5");bad.put("maximum","1");send(actor,post("/api/v1/expense-forms"),Map.of("definition",definition(bad),"reason","Range")).andExpect(status().isUnprocessableEntity());
        bad=field("code","TEXT");bad.put("requiredWhen",condition("ALL",compare("currency","GT","LKR")));send(actor,post("/api/v1/expense-forms"),Map.of("definition",definition(bad),"reason","Operator")).andExpect(status().isUnprocessableEntity());
    }
    @Test void staleConcurrentPublicationAndDeactivationDoNotReviveOldDefinitions()throws Exception{
        var actor=owner();String old=form(actor,definition(field("old","TEXT")));String newest=form(actor,definition(field("new","TEXT")));
        send(actor,post("/api/v1/expense-forms/"+newest+"/deactivate"),Map.of("version",0)).andExpect(status().isConflict());
        send(actor,post("/api/v1/expense-forms/"+newest+"/deactivate"),Map.of("version",1)).andExpect(status().isOk());call(actor,get("/api/v1/expense-forms/current")).andExpect(jsonPath("$.form").doesNotExist());
        send(actor,post("/api/v1/expense-forms/"+old+"/deactivate"),Map.of("version",1)).andExpect(status().isConflict());
        String draft=id(send(actor,post("/api/v1/expense-forms"),Map.of("definition",definition(),"reason","Concurrent")));var pool=java.util.concurrent.Executors.newFixedThreadPool(2);try{var gate=new java.util.concurrent.CountDownLatch(1);var a=pool.submit(()->{gate.await();return send(actor,post("/api/v1/expense-forms/"+draft+"/publish"),Map.of("version",0)).andReturn().getResponse().getStatus();});var b=pool.submit(()->{gate.await();return send(actor,post("/api/v1/expense-forms/"+draft+"/publish"),Map.of("version",0)).andReturn().getResponse().getStatus();});gate.countDown();var statuses=new ArrayList<>(List.of(a.get(),b.get()));Collections.sort(statuses);assertEquals(List.of(200,409),statuses);}finally{pool.shutdownNow();}
    }
    @Test void existingExpenseWithoutCustomFormRemainsReadableButMustAdoptBeforeNextSubmission()throws Exception{
        var actor=owner();String cat=category(actor);String id=create(actor,cat).path("id").asText();String form=form(actor,definition(field("note","TEXT")));assertEquals(id,detail(actor,id).path("expense").path("id").asText());
        send(actor,post("/api/v1/expenses/"+id+"/submit"),Map.of("version",version(actor,id),"comment","Legacy draft")).andExpect(status().isConflict());edit(actor,id,values(cat,form,Map.of("note","Migrated explicitly")));
    }
}
