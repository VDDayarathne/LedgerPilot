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

abstract class JournalTestFixture extends ExpenseTestFixture {
    @Autowired JournalRepository journalRecords;@Autowired JournalLineRepository journalLines;@Autowired JournalOutboxRepository outbox;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    record Setup(Actor owner,Actor accountant,Actor approver,String expense,String cost,String offset,String tax,String period){}
    String account(Actor a,String code,String type)throws Exception{return id(send(a,post("/api/v1/ledger/accounts"),Map.of("code",code,"name","Test account "+code,"type",type)).andExpect(status().isCreated()));}
    Setup setup()throws Exception{
        var a=owner();var accountant=member(a,Role.ACCOUNTANT);var approver=member(a,Role.APPROVER);String cat=category(a);String cost=node(call(a,get("/api/v1/expenses/configuration"))).path("categories").get(0).path("accountId").asText();String offset=account(a,"2200","LIABILITY"),taxAcc=account(a,"1400","ASSET");
        String tax=id(send(a,post("/api/v1/ledger/tax-codes"),Map.of("code","INPUT18","name","Synthetic input tax","rate","18","accountId",taxAcc,"recoverable",true)).andExpect(status().isCreated()));
        String period=id(send(a,post("/api/v1/ledger/periods"),Map.of("name","December","startDate","2026-12-01","endDate","2026-12-31")).andExpect(status().isCreated()));policy(a,spec(List.of(stage("Independent check",1,approver))));String expense=create(a,cat).path("id").asText();action(a,expense,"submit");vote(approver,expense,1,"APPROVE");return new Setup(a,accountant,approver,expense,cost,offset,tax,period);
    }
    Map<String,Object> draft(Setup s,boolean recoverable){var d=new LinkedHashMap<String,Object>();d.put("accountingDate","2026-12-14");d.put("offsetAccountId",s.offset());d.put("taxTreatment",recoverable?"RECOVERABLE":"EXPENSE");d.put("taxCodeId",recoverable?s.tax():null);d.put("lineAccountIds",List.of(s.cost()));d.put("reason","Reviewed approved receipt and account mappings");return d;}
    JsonNode createJournal(Setup s,boolean recoverable)throws Exception{return node(send(s.owner(),post("/api/v1/journals"),Map.of("expenseId",s.expense(),"draft",draft(s,recoverable))).andExpect(status().isCreated()));}
    JsonNode journal(Actor a,String id)throws Exception{return node(call(a,get("/api/v1/journals/"+id)).andExpect(status().isOk()));}
    long jversion(Actor a,String id)throws Exception{return journal(a,id).path("journal").path("version").asLong();}
    ResultActions journalAction(Actor a,String id,String action,long version,String comment)throws Exception{return send(a,post("/api/v1/journals/"+id+"/"+action),Map.of("version",version,"comment",comment));}
    JsonNode journalAction(Actor a,String id,String action)throws Exception{return node(journalAction(a,id,action,jversion(a,id),"Test "+action).andExpect(status().isOk()));}
    String posted(Setup s,boolean recoverable)throws Exception{String id=createJournal(s,recoverable).path("id").asText();journalAction(s.owner(),id,"review");journalAction(s.accountant(),id,"post");return id;}
    void periodState(Setup s,boolean closed,long version)throws Exception{send(s.owner(),patch("/api/v1/ledger/periods/"+s.period()),Map.of("closed",closed,"reason","Test period control","version",version)).andExpect(status().isOk());}


}
