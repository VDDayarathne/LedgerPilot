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
class MasterDataIntegrationTests extends ExpenseTestFixture {
    Map<String,Object> create(String kind,String code,String name){var value=new LinkedHashMap<String,Object>();value.put("kind",kind);value.put("code",code);value.put("name",name);value.put("description","Synthetic master data");return value;}
    Map<String,Object> update(String name,long version,boolean active){var value=new LinkedHashMap<String,Object>();value.put("name",name);value.put("description","Synthetic updated data");value.put("version",version);value.put("active",active);return value;}

    @Test void tenantIsolationAuthorizationAndReadOnlySystemDefaults()throws Exception{
        var owner=owner();var other=owner();var admin=member(owner,Role.ADMIN);var employee=member(owner,Role.EMPLOYEE);var accountant=member(owner,Role.ACCOUNTANT);
        call(employee,get("/api/v1/master-data/catalog")).andExpect(status().isOk()).andExpect(jsonPath("$.canManage").value(false)).andExpect(jsonPath("$.systemDefaults[0].scope").value("SYSTEM"));
        String record=id(send(admin,post("/api/v1/master-data"),create("BRANCH","HQ","Head office")).andExpect(status().isCreated()));
        call(other,get("/api/v1/master-data/"+record)).andExpect(status().isNotFound());
        call(other,get("/api/v1/master-data/"+record+"/history")).andExpect(status().isNotFound());
        send(other,put("/api/v1/master-data/"+record),update("Foreign edit",0,true)).andExpect(status().isNotFound());
        send(employee,post("/api/v1/master-data"),create("PROJECT","NO","Denied")).andExpect(status().isForbidden());
        send(accountant,put("/api/v1/master-data/"+record),update("Denied",0,true)).andExpect(status().isForbidden());
        call(other,get("/api/v1/master-data").param("kind","BRANCH")).andExpect(jsonPath("$.totalElements").value(0));
        send(owner,put("/api/v1/master-data/system:INVOICE"),update("Overwrite default",0,false)).andExpect(status().isNotFound());
        send(owner,post("/api/v1/master-data"),create("DOCUMENT_TYPE","INVOICE","Organization invoice label")).andExpect(status().isCreated());
    }
    @Test void updatesRetainHistoryAndRejectStaleVersionsAndDuplicateCodes()throws Exception{
        var actor=owner();String record=id(send(actor,post("/api/v1/master-data"),create("PROJECT","P1","Initial")).andExpect(status().isCreated()));
        send(actor,post("/api/v1/master-data"),create("PROJECT","P1","Duplicate")).andExpect(status().isConflict());
        send(actor,put("/api/v1/master-data/"+record),update("Changed",0,false)).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false)).andExpect(jsonPath("$.version").value(1));
        send(actor,put("/api/v1/master-data/"+record),update("Stale",0,true)).andExpect(status().isConflict());
        send(actor,put("/api/v1/master-data/"+record),update("Restored",1,true)).andExpect(status().isOk());
        var events=node(call(actor,get("/api/v1/master-data/"+record+"/history")).andExpect(status().isOk()));
        assertEquals(3,events.path("totalElements").asInt());assertTrue(events.toString().contains("Initial"));assertTrue(events.toString().contains("Changed"));
    }
    @Test void relationshipsAndEffectiveDatesAreValidatedAndParentsProtected()throws Exception{
        var actor=owner();var outsider=owner();String branch=id(send(actor,post("/api/v1/master-data"),create("BRANCH","HQ","Head office")));
        String foreign=id(send(outsider,post("/api/v1/master-data"),create("BRANCH","HQ","Other office")));
        var child=create("COST_CENTER","OPS","Operations");child.put("branchId",foreign);
        send(actor,post("/api/v1/master-data"),child).andExpect(status().isNotFound());child.put("branchId",branch);
        String id=id(send(actor,post("/api/v1/master-data"),child).andExpect(status().isCreated()));
        send(actor,put("/api/v1/master-data/"+branch),update("HQ",0,false)).andExpect(status().isConflict());
        var disable=update("Operations",0,false);disable.put("branchId",branch);send(actor,put("/api/v1/master-data/"+id),disable).andExpect(status().isOk());
        send(actor,put("/api/v1/master-data/"+branch),update("HQ",0,false)).andExpect(status().isOk());
        var bad=create("PROJECT","BAD","Bad dates");bad.put("validFrom","2026-12-31");bad.put("validUntil","2026-01-01");send(actor,post("/api/v1/master-data"),bad).andExpect(status().isUnprocessableEntity());
        var term=create("PAYMENT_TERM","NET30","Net 30");send(actor,post("/api/v1/master-data"),term).andExpect(status().isUnprocessableEntity());term.put("paymentDays",30);send(actor,post("/api/v1/master-data"),term).andExpect(status().isCreated());
    }
    @Test void importRollsBackEntireBatchAndServerSortSearchAndPaginationApply()throws Exception{
        var actor=owner();var first=create("PROJECT","A","Alpha");var duplicate=create("PROJECT","A","Duplicate");
        send(actor,post("/api/v1/master-data/import"),Map.of("records",List.of(first,duplicate))).andExpect(status().isConflict());
        call(actor,get("/api/v1/master-data").param("kind","PROJECT")).andExpect(jsonPath("$.totalElements").value(0));
        send(actor,post("/api/v1/master-data/import"),Map.of("records",List.of(first,create("PROJECT","C","Charlie"),create("PROJECT","B","Beta")))).andExpect(status().isOk());
        call(actor,get("/api/v1/master-data").param("kind","PROJECT").param("sort","code,desc").param("page","1").param("size","1")).andExpect(jsonPath("$.content[0].code").value("B")).andExpect(jsonPath("$.totalElements").value(3));
        call(actor,get("/api/v1/master-data").param("kind","PROJECT").param("q","%_")).andExpect(jsonPath("$.totalElements").value(0));
        call(actor,get("/api/v1/master-data").param("kind","PROJECT").param("q","alpha")).andExpect(jsonPath("$.totalElements").value(1));
        call(actor,get("/api/v1/master-data").param("kind","PROJECT").param("sort","tenantId,asc")).andExpect(status().isUnprocessableEntity());
        call(actor,get("/api/v1/master-data").param("kind","PROJECT").param("size","101")).andExpect(status().isUnprocessableEntity());
    }
    @Test void concurrentUpdatesHaveOneWinnerAndOneConflict()throws Exception{
        var actor=owner();String record=id(send(actor,post("/api/v1/master-data"),create("PROJECT","CONCURRENT","Original")));
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var gate=new java.util.concurrent.CountDownLatch(1);
            var a=pool.submit(()->{gate.await();return send(actor,put("/api/v1/master-data/"+record),update("First",0,true)).andReturn().getResponse().getStatus();});
            var b=pool.submit(()->{gate.await();return send(actor,put("/api/v1/master-data/"+record),update("Second",0,true)).andReturn().getResponse().getStatus();});
            gate.countDown();var statuses=new ArrayList<>(List.of(a.get(),b.get()));Collections.sort(statuses);assertEquals(List.of(200,409),statuses);
            call(actor,get("/api/v1/master-data/"+record+"/history")).andExpect(jsonPath("$.totalElements").value(2));
        } finally {pool.shutdownNow();}
    }
}
