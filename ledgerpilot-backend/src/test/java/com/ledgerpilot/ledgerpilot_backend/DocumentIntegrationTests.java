package com.ledgerpilot.ledgerpilot_backend;

import com.jayway.jsonpath.JsonPath;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import com.ledgerpilot.ledgerpilot_backend.documents.application.*;
import com.ledgerpilot.ledgerpilot_backend.documents.persistence.*;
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
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class DocumentIntegrationTests {
    @Autowired MockMvc mvc; @Autowired UserRepository users; @Autowired TenantRepository tenants;
    @Autowired MembershipRepository memberships; @Autowired DocumentJobs worker;
    @Autowired JobRepository jobs; @Autowired DocumentRepository documents; @Autowired ResultRepository results;
    @Autowired DocumentStorage storage; @Autowired ObjectMapper json;
    record Actor(String user,String tenant){}
    Actor actor(Role role){
        var user=new UserAccount(UUID.randomUUID()+"@example.test","not-a-real-password","Document tester");user.setEmailVerified(true);user=users.saveAndFlush(user);
        var tenant=tenants.saveAndFlush(new Tenant("Document test","document-"+UUID.randomUUID()));memberships.saveAndFlush(new Membership(tenant,user,role));
        return new Actor(user.getId(),tenant.getId());
    }
    Actor member(Actor owner,Role role){
        var user=users.saveAndFlush(new UserAccount(UUID.randomUUID()+"@example.test","not-a-real-password","Other tester"));
        memberships.saveAndFlush(new Membership(tenants.findById(owner.tenant()).orElseThrow(),user,role));return new Actor(user.getId(),owner.tenant());
    }
    ResultActions call(Actor a,AbstractMockHttpServletRequestBuilder<?> r)throws Exception{return mvc.perform(r.with(jwt().jwt(j->j.subject(a.user()).claim("tid",a.tenant()))));}
    byte[] png()throws Exception{
        var image=new java.awt.image.BufferedImage(20,20,java.awt.image.BufferedImage.TYPE_INT_RGB);
        var output=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",output);return output.toByteArray();
    }
    String upload(Actor a)throws Exception{return upload(a,UUID.randomUUID().toString(),"receipt.png",png());}
    String upload(Actor a,String key,String filename,byte[] data)throws Exception{
        String id=JsonPath.read(call(a,multipart("/api/v1/documents").file(new MockMultipartFile("file",filename,"image/png",data)).header("Idempotency-Key",key))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString(),"$.id");
        // Avoid platform clock/SQL timestamp precision at the immediate lease boundary.
        var job=jobs.findByTenantIdAndDocumentId(a.tenant(),id).orElseThrow();job.setAvailableAt(Instant.now().minusSeconds(1));jobs.saveAndFlush(job);return id;
    }
    long version(Actor a,String id)throws Exception{return ((Number)JsonPath.read(call(a,get("/api/v1/documents/"+id)).andReturn().getResponse().getContentAsString(),"$.document.version")).longValue();}
    DocumentProcessor.Outcome success(){return new DocumentProcessor.Outcome(true,true,false,null,json.readTree("{\"schemaVersion\":1,\"provider\":\"test-fixture\",\"pages\":[],\"fields\":{},\"issues\":[\"HUMAN_REVIEW_REQUIRED\"]}"));}
    DocumentJobs.Claim claim(String id){
        // Earlier test cases may leave queued uploads. Drain each through an explicit test-only processor outcome.
        for(int i=0;i<100;i++){
            var c=worker.claim().orElseThrow();
            if(c.input().documentId().equals(id))return c;
            worker.finish(c,success());
        }
        throw new AssertionError("Target job not found");
    }
    String review(long version,boolean duplicate){return "{\"merchant\":\"Sample Store\",\"date\":\"2026-12-01\",\"currency\":\"LKR\",\"subtotal\":\"100.00\",\"tax\":\"18.00\",\"total\":\"118.00\",\"reference\":\"TEST-001\",\"reason\":\"Compared with source\",\"duplicateAcknowledged\":"+duplicate+",\"version\":"+version+"}";}

    @Test void uploadIsIdempotentEncryptedAndQuarantined()throws Exception{
        var a=actor(Role.OWNER);String key=UUID.randomUUID().toString();byte[] data=png();String id=upload(a,key,"receipt.png",data);
        assertEquals(id,upload(a,key,"receipt.png",data));
        call(a,get("/api/v1/documents")).andExpect(jsonPath("$.totalElements").value(1));
        call(a,get("/api/v1/documents/"+id+"/content")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DOCUMENT_QUARANTINED"));
        call(a,multipart("/api/v1/documents").file(new MockMultipartFile("file","different.png","image/png",data)).header("Idempotency-Key",key))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("UPLOAD_KEY_REUSED"));
        var d=documents.findByTenantIdAndId(a.tenant(),id).orElseThrow();assertArrayEquals(data,storage.read(d.getStorageKey()));
        try(var files=java.nio.file.Files.walk(java.nio.file.Path.of(System.getProperty("java.io.tmpdir"),"ledgerpilot-tests",a.tenant()))){
            assertTrue(files.filter(java.nio.file.Files::isRegularFile).allMatch(p->{try{return !Arrays.equals(data,java.nio.file.Files.readAllBytes(p));}catch(Exception ex){return false;}}));
        }
    }

    @Test void contentTypesNamesAndRoleAccessAreValidated()throws Exception{
        var a=actor(Role.OWNER);
        call(a,multipart("/api/v1/documents").file(new MockMultipartFile("file","../receipt.png","image/png",png())).header("Idempotency-Key",UUID.randomUUID()))
                .andExpect(status().isBadRequest());
        call(a,multipart("/api/v1/documents").file(new MockMultipartFile("file","receipt.pdf","application/pdf",png())).header("Idempotency-Key",UUID.randomUUID()))
                .andExpect(status().is(415));
        call(a,multipart("/api/v1/documents").file(new MockMultipartFile("file","receipt.png","image/png",new byte[0])).header("Idempotency-Key",UUID.randomUUID()))
                .andExpect(status().is(413));
        call(a,multipart("/api/v1/documents").file(new MockMultipartFile("file","receipt.png","image/png",png())))
                .andExpect(status().isBadRequest());
        var viewer=actor(Role.VIEWER);
        call(viewer,multipart("/api/v1/documents").file(new MockMultipartFile("file","receipt.png","image/png",png())).header("Idempotency-Key",UUID.randomUUID()))
                .andExpect(status().isForbidden());
        call(actor(Role.ADMIN),get("/api/v1/documents")).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/documents")).andExpect(status().isUnauthorized());
    }

    @Test void tenantAndEmployeeOwnershipAreEnforcedOnEveryResource()throws Exception{
        var owner=actor(Role.OWNER);var employee=member(owner,Role.EMPLOYEE);var coworker=member(owner,Role.EMPLOYEE);var foreign=actor(Role.OWNER);
        String id=upload(employee);
        for(var denied:List.of(coworker,foreign)){
            call(denied,get("/api/v1/documents/"+id)).andExpect(status().isNotFound());
            call(denied,get("/api/v1/documents/"+id+"/content")).andExpect(status().isNotFound());
            call(denied,post("/api/v1/documents/"+id+"/retry").contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}"))
                    .andExpect(status().isNotFound());
            call(denied,post("/api/v1/documents/"+id+"/reviews").contentType(MediaType.APPLICATION_JSON).content(review(0,true)))
                    .andExpect(status().isNotFound());
            call(denied,get("/api/v1/documents")).andExpect(jsonPath("$.totalElements").value(0));
        }
        call(owner,get("/api/v1/documents/"+id)).andExpect(status().isOk());
        worker.finish(claim(id),success());
        call(employee,get("/api/v1/documents/"+id+"/content")).andExpect(status().isOk()).andExpect(header().string("X-Content-Type-Options","nosniff"));
    }

    @Test void extractionNeedsExplicitValidatedReviewAndCannotBecomeAccountingApproval()throws Exception{
        var a=actor(Role.OWNER);String id=upload(a);long old=version(a,id);worker.finish(claim(id),success());
        call(a,get("/api/v1/documents/"+id)).andExpect(jsonPath("$.document.status").value("REVIEW_REQUIRED"))
                .andExpect(jsonPath("$.extractions.length()").value(1)).andExpect(jsonPath("$.reviews.length()").value(0));
        call(a,post("/api/v1/documents/"+id+"/reviews").contentType(MediaType.APPLICATION_JSON).content(review(old,true)))
                .andExpect(status().isConflict());
        long current=version(a,id);
        call(a,post("/api/v1/documents/"+id+"/reviews").contentType(MediaType.APPLICATION_JSON).content(review(current,true).replace("118.00","119.00")))
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("DOCUMENT_TOTAL_MISMATCH"));
        call(a,post("/api/v1/documents/"+id+"/reviews").contentType(MediaType.APPLICATION_JSON).content(review(current,true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REVIEWED"));
        call(a,post("/api/v1/documents/"+id+"/retry").contentType(MediaType.APPLICATION_JSON).content("{\"version\":"+version(a,id)+"}"))
                .andExpect(status().isConflict());
        call(a,get("/api/v1/documents/"+id)).andExpect(jsonPath("$.reviews.length()").value(1))
                .andExpect(jsonPath("$.reviews[0].snapshot.total").value("118.00"));
        call(a,get("/api/v1/audit-events")).andExpect(jsonPath("$.content[?(@.action == 'DOCUMENT_REVIEWED')]").isNotEmpty());
    }

    @Test void duplicateWarningMustBeAcknowledgedAndUnsafeFilesStayBlocked()throws Exception{
        var a=actor(Role.OWNER);String first=upload(a),second=upload(a);worker.finish(claim(first),success());worker.finish(claim(second),success());
        call(a,post("/api/v1/documents/"+second+"/reviews").contentType(MediaType.APPLICATION_JSON).content(review(version(a,second),false)))
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("DUPLICATE_ACKNOWLEDGEMENT_REQUIRED"));
        String unsafe=upload(a);worker.finish(claim(unsafe),new DocumentProcessor.Outcome(false,false,false,"UNSAFE_OR_INVALID_DOCUMENT",null));
        call(a,get("/api/v1/documents/"+unsafe+"/content")).andExpect(status().isConflict());
        call(a,post("/api/v1/documents/"+unsafe+"/reviews").contentType(MediaType.APPLICATION_JSON).content(review(version(a,unsafe),true)))
                .andExpect(status().isConflict());
        call(a,post("/api/v1/documents/"+unsafe+"/retry").contentType(MediaType.APPLICATION_JSON).content("{\"version\":"+version(a,unsafe)+"}"))
                .andExpect(status().isConflict());
    }

    @Test void failedOcrCanBeReviewedManuallyOnlyAfterSafetyPassed()throws Exception{
        var a=actor(Role.OWNER);String id=upload(a);worker.finish(claim(id),new DocumentProcessor.Outcome(false,true,true,"OCR_FAILED",null));
        call(a,post("/api/v1/documents/"+id+"/reviews").contentType(MediaType.APPLICATION_JSON).content(review(version(a,id),true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REVIEWED"));
        call(a,get("/api/v1/documents/"+id)).andExpect(jsonPath("$.extractions.length()").value(0)).andExpect(jsonPath("$.reviews.length()").value(1));
    }

    @Test void expiredLeaseCannotOverwriteNewerAttempt()throws Exception{
        var a=actor(Role.OWNER);String id=upload(a);var old=claim(id);
        var j=jobs.findByTenantIdAndDocumentId(a.tenant(),id).orElseThrow();j.setLeaseUntil(Instant.now().minusSeconds(1));jobs.saveAndFlush(j);
        var next=claim(id);assertNotEquals(old.leaseToken(),next.leaseToken());worker.finish(old,success());
        assertTrue(results.findAllByTenantIdAndDocumentIdOrderByAttemptDesc(a.tenant(),id).isEmpty());
        worker.finish(next,success());assertEquals(1,results.findAllByTenantIdAndDocumentIdOrderByAttemptDesc(a.tenant(),id).size());
        worker.finish(next,success());assertEquals(1,results.findAllByTenantIdAndDocumentIdOrderByAttemptDesc(a.tenant(),id).size());
    }

    @Test void suspendedUploaderIsRecheckedByBackgroundWorker()throws Exception{
        var a=actor(Role.OWNER);String id=upload(a);var c=claim(id);
        var member=memberships.findByTenantIdAndUserId(a.tenant(),a.user()).orElseThrow();member.setStatus(MembershipStatus.SUSPENDED);memberships.saveAndFlush(member);
        worker.finish(c,success());assertEquals("FAILED_TERMINAL",documents.findByTenantIdAndId(a.tenant(),id).orElseThrow().getStatus());
        assertEquals("QUARANTINED",documents.findByTenantIdAndId(a.tenant(),id).orElseThrow().getScanStatus());
        assertTrue(results.findAllByTenantIdAndDocumentIdOrderByAttemptDesc(a.tenant(),id).isEmpty());
    }

    @Test void concurrentWorkersCannotClaimTheSameDocument()throws Exception{
        for(int i=0;i<100;i++){
            var prior=worker.claim();if(prior.isEmpty())break;worker.finish(prior.get(),success());
        }
        var a=actor(Role.OWNER);String id=upload(a);var start=new CountDownLatch(1);
        try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
            Callable<Optional<DocumentJobs.Claim>> task=()->{start.await();return worker.claim();};
            var first=pool.submit(task);var second=pool.submit(task);start.countDown();
            var claims=java.util.stream.Stream.of(first.get(15,TimeUnit.SECONDS),second.get(15,TimeUnit.SECONDS))
                    .flatMap(Optional::stream).filter(c->c.input().documentId().equals(id)).toList();
            assertEquals(1,claims.size());worker.finish(claims.getFirst(),success());
        }
    }

    @Test void scannerOutageKeepsQuarantineAndRetryDoesNotBypassIt()throws Exception{
        var a=actor(Role.OWNER);String id=upload(a);
        worker.finish(claim(id),new DocumentProcessor.Outcome(false,false,true,"SCANNER_UNAVAILABLE",null));
        call(a,get("/api/v1/documents/"+id)).andExpect(jsonPath("$.document.scanStatus").value("QUARANTINED"));
        call(a,post("/api/v1/documents/"+id+"/reviews").contentType(MediaType.APPLICATION_JSON).content(review(version(a,id),true)))
                .andExpect(status().isConflict());
        call(a,post("/api/v1/documents/"+id+"/retry").contentType(MediaType.APPLICATION_JSON).content("{\"version\":"+version(a,id)+"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.scanStatus").value("QUARANTINED"));
    }
}
