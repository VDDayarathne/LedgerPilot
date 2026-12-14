package com.ledgerpilot.ledgerpilot_backend;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.data.domain.PageRequest;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import com.ledgerpilot.ledgerpilot_backend.common.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class SortedListsIntegrationTests extends ExpenseTestFixture {
    @Autowired com.ledgerpilot.ledgerpilot_backend.documents.persistence.DocumentRepository documentRecords;
    @Test void sortKeysAreAllowListedAndAlwaysHaveStableTieBreaker(){
        var page=ListSort.apply(PageRequest.of(2,10),"name,desc","name,asc",Map.of("name","name"));
        assertEquals(2,page.getPageNumber());assertEquals(10,page.getPageSize());
        assertEquals(List.of("name","id"),page.getSort().stream().map(x->x.getProperty()).toList());
        for(var value:List.of("name","name,ASC","name,asc,id","tenantId,asc","name desc,asc","name,asc;delete"))assertThrows(ApiException.class,()->ListSort.apply(PageRequest.of(0,10),value,"name,asc",Map.of("name","name")));
    }
    @Test void accountSortingRunsBeforePaginationAndKeepsTenantAndRoleScopes()throws Exception{
        var a=owner();var outsider=owner();var admin=member(a,Role.ADMIN);
        for(var code:List.of("5003","5001","5002"))send(a,post("/api/v1/ledger/accounts"),Map.of("code",code,"name","Same name","type","EXPENSE")).andExpect(status().isCreated());
        send(outsider,post("/api/v1/ledger/accounts"),Map.of("code","0001","name","Foreign","type","EXPENSE")).andExpect(status().isCreated());
        call(a,get("/api/v1/ledger/accounts").param("sort","code,asc").param("size","1").param("page","1")).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].code").value("5002")).andExpect(jsonPath("$.totalElements").value(3));
        call(a,get("/api/v1/ledger/accounts").param("sort","code,desc").param("size","1")).andExpect(jsonPath("$.content[0].code").value("5003"));
        call(admin,get("/api/v1/ledger/accounts").param("sort","code,asc")).andExpect(status().isForbidden());
        for(var path:List.of("/ledger/accounts","/ledger/periods","/ledger/tax-codes","/documents","/expenses","/journals"))call(a,get("/api/v1"+path).param("sort","tenantId,asc")).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("INVALID_SORT"));
    }
    @Test void documentSearchSortAndReextractionPreserveEvidenceAndReviewBoundaries()throws Exception{
        var a=owner();String first=source(a,png(),false);String second=source(a,png(),false);var employee=member(a,Role.EMPLOYEE);
        call(a,get("/api/v1/documents").param("q","expense.png").param("sort","filename,asc").param("size","1")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        call(a,get("/api/v1/documents").param("q","%_")).andExpect(jsonPath("$.totalElements").value(0));
        call(employee,get("/api/v1/documents").param("sort","createdAt,asc")).andExpect(jsonPath("$.totalElements").value(0));
        var before=node(call(a,get("/api/v1/documents/"+first)));long version=before.path("document").path("version").asLong();
        send(employee,post("/api/v1/documents/"+first+"/reextract"),Map.of("version",version)).andExpect(status().isNotFound());
        send(a,post("/api/v1/documents/"+first+"/reextract"),Map.of("version",version)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("QUEUED"));
        var after=node(call(a,get("/api/v1/documents/"+first)));assertEquals(before.path("extractions").size(),after.path("extractions").size());assertEquals(0,after.path("reviews").size());
        send(a,post("/api/v1/documents/"+first+"/reextract"),Map.of("version",version)).andExpect(status().isConflict());
        var quarantined=documentRecords.findByTenantIdAndId(a.tenant(),second).orElseThrow();quarantined.setScanStatus("QUARANTINED");documentRecords.saveAndFlush(quarantined);
        long quarantinedVersion=node(call(a,get("/api/v1/documents/"+second))).path("document").path("version").asLong();
        send(a,post("/api/v1/documents/"+second+"/reextract"),Map.of("version",quarantinedVersion)).andExpect(status().isConflict());
        String finalized=source(a);long finalVersion=node(call(a,get("/api/v1/documents/"+finalized))).path("document").path("version").asLong();
        send(a,post("/api/v1/documents/"+finalized+"/reextract"),Map.of("version",finalVersion)).andExpect(status().isConflict());
    }
    @Test void decimalExpenseSortIsNumericAndFiltersRemainServerScoped()throws Exception{
        var a=owner();String cat=category(a);
        var amounts=Map.of("Zulu","2.00","Alpha","10.00","Middle","100.00");
        for(var name:List.of("Zulu","Alpha","Middle")) {
            String document=source(a,png(),false);long version=node(call(a,get("/api/v1/documents/"+document))).path("document").path("version").asLong();
            send(a,post("/api/v1/documents/"+document+"/reviews"),Map.of("merchant","Test Store","date","2026-12-01","currency","LKR","subtotal",amounts.get(name),"tax","0.00","total",amounts.get(name),"reference",name,"reason","Synthetic sort test","duplicateAcknowledged",false,"version",version)).andExpect(status().isOk());
            var f=fields(cat);f.put("description",name);f.put("lines",List.of(Map.of("description",name,"net",amounts.get(name),"tax","0.00")));
            send(a,post("/api/v1/expenses"),Map.of("documentId",document,"fields",f)).andExpect(status().isCreated());
        }
        call(a,get("/api/v1/expenses").param("sort","total,asc").param("size","1").param("page","1")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3)).andExpect(jsonPath("$.content[0].total").value("10.00"));
        call(a,get("/api/v1/expenses").param("sort","total,desc").param("size","1")).andExpect(jsonPath("$.content[0].total").value("100.00"));
        call(a,get("/api/v1/expenses").param("sort","total,desc").param("q","Alpha")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].description").value("Alpha"));
    }
}
