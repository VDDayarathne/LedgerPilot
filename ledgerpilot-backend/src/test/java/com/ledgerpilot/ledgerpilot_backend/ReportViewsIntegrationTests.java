package com.ledgerpilot.ledgerpilot_backend;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ReportViewsIntegrationTests extends JournalTestFixture {
    Map<String,Object> spec(String kind){return new LinkedHashMap<>(Map.of("name","Synthetic monthly review","kind",kind,"endMonth","2026-12","rolling",false,"chart","stacked","widgets",List.of("accounts","metrics","trend")));}
    @Test void savedViewsRoundTripConflictDeleteAndKeepDashboardUnique()throws Exception{
        var a=owner();var d=spec("DASHBOARD");var saved=node(send(a,post("/api/v1/ledger/report-views"),d).andExpect(status().isCreated()));String id=saved.path("id").asText();
        send(a,post("/api/v1/ledger/report-views"),d).andExpect(status().isConflict());d.put("chart","area");
        send(a,put("/api/v1/ledger/report-views/"+id),Map.of("definition",d,"version",0)).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1)).andExpect(jsonPath("$.definition.chart").value("area"));
        send(a,put("/api/v1/ledger/report-views/"+id),Map.of("definition",d,"version",0)).andExpect(status().isConflict());
        call(a,delete("/api/v1/ledger/report-views/"+id).param("version","0")).andExpect(status().isConflict());
        call(a,get("/api/v1/ledger/report-views")).andExpect(jsonPath("$[0].definition.widgets[0]").value("accounts"));
        call(a,delete("/api/v1/ledger/report-views/"+id).param("version","1")).andExpect(status().isNoContent());call(a,get("/api/v1/ledger/report-views")).andExpect(jsonPath("$.length()").value(0));
        assertTrue(jdbc.queryForObject("select count(*) from audit_events where tenant_id=? and action='REPORT_VIEW_DELETED'",Integer.class,a.tenant())>0);
    }
    @Test void otherTenantsAndOtherUsersCannotReadOrMutatePersonalViews()throws Exception{
        var a=owner();var other=owner();var viewer=member(a,Role.VIEWER);var d=spec("REPORT");String id=id(send(a,post("/api/v1/ledger/report-views"),d).andExpect(status().isCreated()));
        for(var actor:List.of(other,viewer)){call(actor,get("/api/v1/ledger/report-views")).andExpect(jsonPath("$.length()").value(0));send(actor,put("/api/v1/ledger/report-views/"+id),Map.of("definition",d,"version",0)).andExpect(status().isNotFound());call(actor,delete("/api/v1/ledger/report-views/"+id).param("version","0")).andExpect(status().isNotFound());}
        send(viewer,post("/api/v1/ledger/report-views"),d).andExpect(status().isCreated());
        for(var role:List.of(Role.EMPLOYEE,Role.APPROVER,Role.ADMIN)){var denied=member(a,role);call(denied,get("/api/v1/ledger/report-views")).andExpect(status().isForbidden());send(denied,post("/api/v1/ledger/report-views"),d).andExpect(status().isForbidden());call(denied,get("/api/v1/ledger/activity").param("endMonth","2026-12")).andExpect(status().isForbidden());call(denied,delete("/api/v1/ledger/report-views/"+id).param("version","0")).andExpect(status().isForbidden());}
    }
    @Test void invalidDatesWidgetsExpressionsAndKindChangesAreRejected()throws Exception{
        var a=owner();for(var widgets:List.of(List.of("unknown"),List.of("metrics","metrics"),List.<String>of())){var d=spec("REPORT");d.put("widgets",widgets);int code=send(a,post("/api/v1/ledger/report-views"),d).andReturn().getResponse().getStatus();assertTrue(code==400||code==422);}
        for(String month:List.of("2026-13","1999-12","9999-01","bad"))call(a,get("/api/v1/ledger/activity").param("endMonth",month)).andExpect(status().isUnprocessableEntity());
        var d=spec("REPORT");d.put("sql","select * from journals");send(a,post("/api/v1/ledger/report-views"),d).andExpect(status().isBadRequest());d.remove("sql");String id=id(send(a,post("/api/v1/ledger/report-views"),d));d.put("kind","DASHBOARD");send(a,put("/api/v1/ledger/report-views/"+id),Map.of("definition",d,"version",0)).andExpect(status().isUnprocessableEntity());
    }
    @Test void activityExactlyMatchesPostedLedgerAndReversalWithoutChangingHistoricalEntries()throws Exception{
        var s=setup();String original=posted(s,true);var before=journal(s.owner(),original).path("journal");var report=node(call(s.owner(),get("/api/v1/ledger/activity").param("endMonth","2026-12")).andExpect(status().isOk()));
        var expected=node(call(s.owner(),get("/api/v1/ledger/trial-balance").param("fromDate","2026-07-01").param("toDate","2026-12-31")));assertEquals(expected,report.path("balance"));assertEquals(6,report.path("months").size());assertEquals("118.00",report.path("balance").path("debitTotal").asText());
        String reversal=id(send(s.owner(),post("/api/v1/journals/"+original+"/reversals"),Map.of("version",jversion(s.owner(),original),"accountingDate","2026-12-14","reason","Synthetic report reversal")));journalAction(s.owner(),reversal,"review");journalAction(s.accountant(),reversal,"post");
        var after=node(call(s.owner(),get("/api/v1/ledger/activity").param("endMonth","2026-12")));assertEquals("236.00",after.path("balance").path("debitTotal").asText());assertEquals("0.00",after.path("balance").path("netDebitTotal").asText());assertTrue(after.path("balance").path("balanced").asBoolean());for(String f:List.of("number","lines","postedAt","debitTotal","creditTotal"))assertEquals(before.path(f),journal(s.owner(),original).path("journal").path(f));
        var empty=node(call(s.owner(),get("/api/v1/ledger/activity").param("endMonth","2025-01")));assertEquals("0.00",empty.path("balance").path("debitTotal").asText());assertEquals("2024-08-01",empty.path("months").get(0).path("from").asText());
        var other=owner();call(other,get("/api/v1/ledger/activity").param("endMonth","2026-12")).andExpect(jsonPath("$.balance.debitTotal").value("0.00"));
    }
}
