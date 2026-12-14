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

abstract class ExpenseTestFixture {
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired UserRepository users;@Autowired TenantRepository tenants;@Autowired MembershipRepository members;
    @Autowired DocumentJobs worker;@Autowired TaskRepository tasks;@Autowired ApprovalReminders reminders;@Autowired VoteRepository votes;
    @Autowired com.ledgerpilot.ledgerpilot_backend.documents.persistence.JobRepository jobs;
    record Actor(String user,String tenant){}
    Actor owner(){var u=user("Owner");var t=tenants.saveAndFlush(new Tenant("Expense test","expense-"+UUID.randomUUID()));members.saveAndFlush(new Membership(t,u,Role.OWNER));return new Actor(u.getId(),t.getId());}
    UserAccount user(String name){var u=new UserAccount(UUID.randomUUID()+"@example.test","not-a-real-password",name);u.setEmailVerified(true);return users.saveAndFlush(u);}
    Actor member(Actor a,Role role){var u=user(role.name()+UUID.randomUUID().toString().substring(0,5));members.saveAndFlush(new Membership(tenants.findById(a.tenant()).orElseThrow(),u,role));return new Actor(u.getId(),a.tenant());}
    ResultActions call(Actor a,AbstractMockHttpServletRequestBuilder<?> r)throws Exception{return mvc.perform(r.with(jwt().jwt(j->j.subject(a.user()).claim("tid",a.tenant()))));}
    ResultActions send(Actor a,AbstractMockHttpServletRequestBuilder<?> r,Object body)throws Exception{return call(a,r.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));}
    JsonNode node(ResultActions r)throws Exception{return json.readTree(r.andReturn().getResponse().getContentAsString());}
    String id(ResultActions r)throws Exception{return node(r).path("id").asText();}
    Map<String,Object> fields(String category){return new LinkedHashMap<>(Map.of("description","Stationery claim","categoryId",category,"project","Office setup","lines",List.of(Map.of("description","Supplies","net","100.00","tax","18.00"))));}
    String category(Actor a)throws Exception{String acc=id(send(a,post("/api/v1/ledger/accounts"),Map.of("code","5000","name","Office supplies","type","EXPENSE")).andExpect(status().isCreated()));return id(send(a,post("/api/v1/expense-categories"),Map.of("code","OFFICE","name","Office supplies","accountId",acc)).andExpect(status().isCreated()));}
    byte[] png()throws Exception{var im=new java.awt.image.BufferedImage(20,20,java.awt.image.BufferedImage.TYPE_INT_RGB);im.setRGB(0,0,UUID.randomUUID().hashCode());var out=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(im,"png",out);return out.toByteArray();}
    String source(Actor a)throws Exception{return source(a,png(),true);}
    String source(Actor a,byte[] bytes,boolean reviewed)throws Exception{
        String id=id(call(a,multipart("/api/v1/documents").file(new MockMultipartFile("file","expense.png","image/png",bytes)).header("Idempotency-Key",UUID.randomUUID())).andExpect(status().isAccepted()));
        var job=jobs.findByTenantIdAndDocumentId(a.tenant(),id).orElseThrow();job.setAvailableAt(Instant.now().minusSeconds(1));jobs.saveAndFlush(job);
        for(int i=0;i<200;i++){var next=worker.claim();if(next.isEmpty())continue;var c=next.get();worker.finish(c,new DocumentProcessor.Outcome(true,true,false,null,json.readTree("{\"schemaVersion\":1,\"provider\":\"test\",\"pages\":[],\"fields\":{},\"issues\":[]}")));if(c.input().documentId().equals(id))break;}
        if(reviewed){long v=node(call(a,get("/api/v1/documents/"+id))).path("document").path("version").asLong();send(a,post("/api/v1/documents/"+id+"/reviews"),Map.of("merchant","Test Store","date","2026-12-01","currency","LKR","subtotal","100.00","tax","18.00","total","118.00","reference","EXPTEST","reason","Verified synthetic receipt","duplicateAcknowledged",true,"version",v)).andExpect(status().isOk());}return id;
    }
    Map<String,Object> stage(String name,int quorum,Actor... people){return Map.of("name",name,"userIds",Arrays.stream(people).map(Actor::user).toList(),"requiredVotes",quorum);}
    Map<String,Object> spec(List<Map<String,Object>> stages){return new LinkedHashMap<>(Map.of("name","Standard expense route","priority",100,"currency","LKR","minimum","0.00","allowDelegation",true,"reminderHours",1,"maxReminders",2,"stages",stages));}
    JsonNode policy(Actor a,Map<String,Object> spec)throws Exception{return node(send(a,post("/api/v1/expense-policies"),Map.of("definition",spec)).andExpect(status().isCreated()));}
    JsonNode create(Actor a,String cat,String document)throws Exception{return node(send(a,post("/api/v1/expenses"),Map.of("documentId",document,"fields",fields(cat))).andExpect(status().isCreated()));}
    JsonNode create(Actor a,String cat)throws Exception{return create(a,cat,source(a));}
    JsonNode detail(Actor a,String id)throws Exception{return node(call(a,get("/api/v1/expenses/"+id)).andExpect(status().isOk()));}
    long version(Actor a,String id)throws Exception{return detail(a,id).path("expense").path("version").asLong();}
    JsonNode action(Actor a,String id,String action)throws Exception{return node(send(a,post("/api/v1/expenses/"+id+"/"+action),Map.of("version",version(a,id),"comment","Test "+action)).andExpect(status().isOk()));}
    JsonNode task(Actor a,String id,int stage,String assignee)throws Exception{for(var t:detail(a,id).path("runs").get(0).path("tasks"))if(t.path("stage").asInt()==stage&&t.path("assigneeId").asText().equals(assignee))return t;throw new AssertionError("Missing task");}
    ResultActions vote(Actor a,String id,String task,String decision,long v)throws Exception{return send(a,post("/api/v1/expenses/"+id+"/decisions"),Map.of("taskId",task,"decision",decision,"version",v,"comment","Synthetic decision "+decision));}
    void vote(Actor a,String id,int stage,String decision)throws Exception{vote(a,id,task(a,id,stage,a.user()).path("id").asText(),decision,version(a,id)).andExpect(status().isOk());}
    ResultActions delegate(Actor a,String id,String task,String target)throws Exception{var body=new LinkedHashMap<String,Object>();body.put("taskId",task);body.put("targetUserId",target);body.put("version",version(a,id));body.put("comment","Test delegation");return send(a,post("/api/v1/expenses/"+id+"/delegations"),body);}


}
