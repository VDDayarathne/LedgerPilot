package com.ledgerpilot.ledgerpilot_backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import java.time.*;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ConfigurationIntegrationTests extends ExpenseTestFixture {
    Map<String,Object> draft(String scope,String value){var input=new LinkedHashMap<String,Object>();input.put("key","MASTER_PAGE_SIZE");input.put("scope",scope);input.put("value",value);input.put("reason","Synthetic configuration test");input.put("effectiveFrom",LocalDate.now(ZoneOffset.UTC).toString());return input;}
    String createSetting(Actor actor,String scope,String value)throws Exception{return id(send(actor,post("/api/v1/configuration"),draft(scope,value)).andExpect(status().isCreated()));}
    void publish(Actor actor,String id)throws Exception{send(actor,post("/api/v1/configuration/"+id+"/publish"),Map.of("version",0)).andExpect(status().isOk());}
    void resolved(Actor actor,String value,String source)throws Exception{call(actor,get("/api/v1/configuration/resolved")).andExpect(status().isOk()).andExpect(jsonPath("$[0].value").value(value)).andExpect(jsonPath("$[0].source").value(source));}

    @Test void draftPreviewPublicationInheritanceAndDeactivation()throws Exception{
        var owner=owner();var employee=member(owner,Role.EMPLOYEE);resolved(employee,"15","SYSTEM");
        send(owner,post("/api/v1/configuration/preview"),draft("ORGANIZATION","25")).andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true));resolved(employee,"15","SYSTEM");
        String org=createSetting(owner,"ORGANIZATION","25");resolved(employee,"15","SYSTEM");publish(owner,org);resolved(employee,"25","ORGANIZATION");
        String user=createSetting(employee,"USER","50");publish(employee,user);resolved(employee,"50","USER");resolved(owner,"25","ORGANIZATION");
        send(employee,post("/api/v1/configuration/"+user+"/deactivate"),Map.of("version",1)).andExpect(status().isOk());resolved(employee,"25","ORGANIZATION");
        send(owner,post("/api/v1/configuration/"+org+"/deactivate"),Map.of("version",1)).andExpect(status().isOk());resolved(employee,"15","SYSTEM");
        call(employee,get("/api/v1/configuration").param("key","MASTER_PAGE_SIZE").param("scope","USER")).andExpect(jsonPath("$.content[0].value").value("50")).andExpect(jsonPath("$.content[0].state").value("RETIRED"));
    }
    @Test void authorizationTenantIsolationAndUserPrivacy()throws Exception{
        var owner=owner();var other=owner();var employee=member(owner,Role.EMPLOYEE);var admin=member(owner,Role.ADMIN);String org=createSetting(admin,"ORGANIZATION","25");
        send(employee,post("/api/v1/configuration"),draft("ORGANIZATION","50")).andExpect(status().isForbidden());
        call(employee,get("/api/v1/configuration").param("key","MASTER_PAGE_SIZE").param("scope","ORGANIZATION")).andExpect(status().isForbidden());
        send(other,post("/api/v1/configuration/"+org+"/publish"),Map.of("version",0)).andExpect(status().isNotFound());resolved(other,"15","SYSTEM");
        String personal=createSetting(employee,"USER","100");send(owner,post("/api/v1/configuration/"+personal+"/publish"),Map.of("version",0)).andExpect(status().isNotFound());
        call(owner,get("/api/v1/configuration").param("key","MASTER_PAGE_SIZE").param("scope","USER")).andExpect(jsonPath("$.totalElements").value(0));
    }
    @Test void validationRejectsUnknownKeysScopesValuesAndDates()throws Exception{
        var actor=owner();var input=draft("USER","7");send(actor,post("/api/v1/configuration"),input).andExpect(status().isUnprocessableEntity());
        input=draft("USER","25");input.put("key","ALLOW_UNBALANCED_POSTING");send(actor,post("/api/v1/configuration"),input).andExpect(status().isUnprocessableEntity());
        input=draft("BRANCH","25");send(actor,post("/api/v1/configuration"),input).andExpect(status().isUnprocessableEntity());
        input=draft("USER","25");input.put("effectiveUntil",LocalDate.now(ZoneOffset.UTC).minusDays(1).toString());send(actor,post("/api/v1/configuration"),input).andExpect(status().isUnprocessableEntity());
        input=draft("USER","25");input.put("reason"," ");send(actor,post("/api/v1/configuration/preview"),input).andExpect(status().isBadRequest());
        call(actor,get("/api/v1/configuration").param("key","MASTER_PAGE_SIZE").param("scope","USER").param("size","101")).andExpect(status().isUnprocessableEntity());
    }
    @Test void schedulesAndExpiryDoNotReviveSupersededOverrides()throws Exception{
        var actor=owner();var today=LocalDate.now(ZoneOffset.UTC);String old=createSetting(actor,"USER","25");publish(actor,old);
        var future=draft("USER","50");future.put("effectiveFrom",today.plusDays(1).toString());String scheduled=id(send(actor,post("/api/v1/configuration"),future));publish(actor,scheduled);resolved(actor,"25","USER");
        var expired=draft("USER","100");expired.put("effectiveFrom",today.minusDays(2).toString());expired.put("effectiveUntil",today.minusDays(1).toString());String dead=id(send(actor,post("/api/v1/configuration"),expired));send(actor,post("/api/v1/configuration/"+dead+"/publish"),Map.of("version",0)).andExpect(status().isUnprocessableEntity());
        String now=createSetting(actor,"USER","15");publish(actor,now);send(actor,post("/api/v1/configuration/"+now+"/deactivate"),Map.of("version",1)).andExpect(status().isOk());resolved(actor,"15","SYSTEM");
    }
    @Test void immutablePublicationRequiresExplicitNewRevisionForRestoration()throws Exception{
        var actor=owner();String a=createSetting(actor,"USER","25");String b=createSetting(actor,"USER","50");publish(actor,b);
        send(actor,post("/api/v1/configuration/"+a+"/publish"),Map.of("version",0)).andExpect(status().isConflict());
        send(actor,put("/api/v1/configuration/"+b),draft("USER","100")).andExpect(status().isNotFound());
        send(actor,post("/api/v1/configuration/"+b+"/deactivate"),Map.of("version",0)).andExpect(status().isConflict());
        String restored=createSetting(actor,"USER","25");publish(actor,restored);resolved(actor,"25","USER");
        call(actor,get("/api/v1/configuration").param("key","MASTER_PAGE_SIZE").param("scope","USER")).andExpect(jsonPath("$.content[0].revision").value(3)).andExpect(jsonPath("$.content[1].value").value("50"));
    }
    @Test void concurrentPublicationHasOneWinner()throws Exception{
        var actor=owner();String id=createSetting(actor,"USER","25");var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try{var gate=new java.util.concurrent.CountDownLatch(1);var a=pool.submit(()->{gate.await();return send(actor,post("/api/v1/configuration/"+id+"/publish"),Map.of("version",0)).andReturn().getResponse().getStatus();});var b=pool.submit(()->{gate.await();return send(actor,post("/api/v1/configuration/"+id+"/publish"),Map.of("version",0)).andReturn().getResponse().getStatus();});gate.countDown();var statuses=new ArrayList<>(List.of(a.get(),b.get()));Collections.sort(statuses);assertEquals(List.of(200,409),statuses);}finally{pool.shutdownNow();}
    }
}
