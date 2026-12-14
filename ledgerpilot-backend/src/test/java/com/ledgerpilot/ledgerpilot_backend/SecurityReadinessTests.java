package com.ledgerpilot.ledgerpilot_backend;
import com.ledgerpilot.ledgerpilot_backend.auth.application.*;
import com.ledgerpilot.ledgerpilot_backend.auth.persistence.MfaCredentialRepository;
import com.ledgerpilot.ledgerpilot_backend.common.security.ProductionGuard;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class SecurityReadinessTests extends ExpenseTestFixture {
    @Autowired org.springframework.context.ApplicationContext context;
    @Autowired com.ledgerpilot.ledgerpilot_backend.authorization.TenantAccessService accessService;
    @Autowired PasswordEncoder passwords;@Autowired MfaService mfa;@Autowired MfaCredentialRepository credentials;
    @Autowired DevMailbox mailbox;
    static final String PASSWORD="Synthetic security test only!";
    Actor identity(){var a=owner();var u=users.findById(a.user()).orElseThrow();u.setPasswordHash(passwords.encode(PASSWORD));users.saveAndFlush(u);return a;}
    String email(Actor a){return users.findById(a.user()).orElseThrow().getEmail();}
    String login(Actor a,String second)throws Exception{var body=new LinkedHashMap<String,Object>();body.put("email",email(a));body.put("password",PASSWORD);if(second!=null)body.put("secondFactor",second);return node(mvc.perform(post("/api/v1/auth/login").with(r->{r.setRemoteAddr(a.user());return r;}).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk())).path("accessToken").asText();}
    byte[] decode(String text){String alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";byte[] result=new byte[text.length()*5/8];int value=0,bits=0,index=0;for(char c:text.toCharArray()){value=(value<<5)|alphabet.indexOf(c);bits+=5;if(bits>=8){bits-=8;result[index++]=(byte)(value>>bits);}}return result;}
    List<String> enroll(Actor a)throws Exception{var enrollment=mfa.begin(a.user(),PASSWORD);return mfa.enable(a.user(),PASSWORD,Totp.code(decode(enrollment.secret()),Instant.now().getEpochSecond()/30));}
    @Test void rfc6238Vector(){assertEquals("287082",Totp.code("12345678901234567890".getBytes(StandardCharsets.US_ASCII),1));assertEquals("JBSWY3DP",Totp.base32("Hello".getBytes(StandardCharsets.US_ASCII)));}
    @Test void mfaEnrollmentEncryptedRecoverySingleUseAndRevocation()throws Exception{
        var a=identity();String old=login(a,null);
        var target=org.springframework.test.util.AopTestUtils.getTargetObject(accessService);
        org.springframework.test.util.ReflectionTestUtils.setField(target,"requireMfa",true);
        try{mvc.perform(get("/api/v1/bank-accounts").header("Authorization","Bearer "+old)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("MFA_ENROLLMENT_REQUIRED"));}
        finally{org.springframework.test.util.ReflectionTestUtils.setField(target,"requireMfa",false);}
        List<String> recovery=enroll(a);assertEquals(10,recovery.size());assertTrue(mfa.status(a.user()).enabled());
        var stored=credentials.findById(a.user()).orElseThrow();assertFalse(stored.getRecoveryHashes().contains(recovery.getFirst()));assertFalse(stored.getEncryptedSecret().contains("otpauth"));
        mvc.perform(get("/api/v1/auth/me").header("Authorization","Bearer "+old)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("email",email(a),"password",PASSWORD)))).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("MFA_REQUIRED"));
        String access=login(a,recovery.getFirst());assertEquals(9,mfa.status(a.user()).recoveryCodesRemaining());
        mvc.perform(get("/api/v1/bank-accounts").header("Authorization","Bearer "+access)).andExpect(status().isOk());
        assertThrows(com.ledgerpilot.ledgerpilot_backend.common.api.ApiException.class,()->mfa.verifyLogin(a.user(),recovery.getFirst()));
        mvc.perform(get("/api/v1/auth/me").header("Authorization","Bearer "+access)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/logout-all").header("Authorization","Bearer "+access)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/auth/me").header("Authorization","Bearer "+access)).andExpect(status().isUnauthorized());
    }
    @Test void totpReplayExpiredEnrollmentAndPasswordProofFail()throws Exception{
        var a=identity();var enrollment=mfa.begin(a.user(),PASSWORD);String code=Totp.code(decode(enrollment.secret()),Instant.now().getEpochSecond()/30);mfa.enable(a.user(),PASSWORD,code);
        assertThrows(com.ledgerpilot.ledgerpilot_backend.common.api.ApiException.class,()->mfa.verifyLogin(a.user(),code));
        assertThrows(com.ledgerpilot.ledgerpilot_backend.common.api.ApiException.class,()->mfa.disable(a.user(),"wrong",code));
        var b=identity();mfa.begin(b.user(),PASSWORD);var c=credentials.findById(b.user()).orElseThrow();c.setEnrollmentExpiresAt(Instant.now().minusSeconds(1));credentials.saveAndFlush(c);
        assertThrows(com.ledgerpilot.ledgerpilot_backend.common.api.ApiException.class,()->mfa.enable(b.user(),PASSWORD,"000000"));assertFalse(mfa.status(b.user()).enabled());
    }
    @Test void recoveryDoesNotBypassSecondFactorAndDisableRevokesSession()throws Exception{
        var a=identity();var codes=enroll(a);String access=login(a,codes.getFirst());
        mvc.perform(post("/api/v1/auth/change-password").header("Authorization","Bearer "+access).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("currentPassword",PASSWORD,"newPassword","Another synthetic password!")))).andExpect(status().isUnauthorized());
        mfa.disable(a.user(),PASSWORD,codes.get(1));assertFalse(mfa.status(a.user()).enabled());
        mvc.perform(get("/api/v1/auth/me").header("Authorization","Bearer "+access)).andExpect(status().isUnauthorized());login(a,null);
    }
    @Test void passwordResetNeedsMfaAndPreservesEnrollment()throws Exception{
        var a=identity();var codes=enroll(a);
        mvc.perform(post("/api/v1/auth/forgot-password").with(r->{r.setRemoteAddr(a.user());return r;}).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("email",email(a))))).andExpect(status().isOk());
        String token=mailbox.forEmail(email(a)).stream().filter(m->m.type().equals("PASSWORD_RESET")).reduce((x,y)->y).orElseThrow().token();
        var reset=new LinkedHashMap<String,Object>(Map.of("token",token,"password","Replacement synthetic passphrase!"));
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(reset))).andExpect(status().isUnauthorized());
        reset.put("secondFactor",codes.getFirst());
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(reset))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(reset))).andExpect(status().isBadRequest());
        assertTrue(mfa.status(a.user()).enabled());assertEquals(9,mfa.status(a.user()).recoveryCodesRemaining());
    }
    @Test void concurrentRecoveryCodeHasOneWinner()throws Exception{
        var a=identity();var code=enroll(a).getFirst();var pool=java.util.concurrent.Executors.newFixedThreadPool(2);var start=new java.util.concurrent.CountDownLatch(1);
        try{java.util.concurrent.Callable<Boolean> claim=()->{start.await();try{return mfa.verifyLogin(a.user(),code);}catch(com.ledgerpilot.ledgerpilot_backend.common.api.ApiException e){return false;}};var first=pool.submit(claim);var second=pool.submit(claim);start.countDown();assertNotEquals(first.get(),second.get());assertEquals(9,mfa.status(a.user()).recoveryCodesRemaining());}finally{pool.shutdownNow();}
    }
    @Test void securityHeadersCorrelationAndActuatorIsolation()throws Exception{
        org.springframework.boot.availability.AvailabilityChangeEvent.publish(context,org.springframework.boot.availability.ReadinessState.ACCEPTING_TRAFFIC);
        org.springframework.boot.availability.AvailabilityChangeEvent.publish(context,org.springframework.boot.availability.LivenessState.CORRECT);
        mvc.perform(get("/actuator/health").header("X-Correlation-Id","safe-request-123"))
            .andExpect(status().isOk()).andExpect(header().string("X-Correlation-Id","safe-request-123"))
            .andExpect(header().string("Content-Security-Policy",org.hamcrest.Matchers.containsString("frame-ancestors 'none'")))
            .andExpect(header().string("X-Content-Type-Options","nosniff")).andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(options("/api/v1/auth/login").header("Origin","https://untrusted.example").header("Access-Control-Request-Method","POST")).andExpect(status().isForbidden());
    }
    @Test void oversizedJsonFailsAtHttpBoundaryWithoutAuthenticationOrParsing()throws Exception{
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("x".repeat(262145)))
            .andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.code").value("JSON_BODY_LIMIT"))
            .andExpect(header().string("Cache-Control","no-store")).andExpect(header().exists("X-Correlation-Id"));
    }
    @Test void productionFailsClosedForUnsafeProfilesCookiesTlsOriginsAndMfa(){
        var e=production();assertDoesNotThrow(()->ProductionGuard.validate(e));
        for(String name:List.of("app.auth.cookie-secure","server.ssl.enabled","app.security.require-privileged-mfa")){var invalid=production().withProperty(name,"false");assertThrows(IllegalStateException.class,()->ProductionGuard.validate(invalid));}
        assertThrows(IllegalStateException.class,()->ProductionGuard.validate(production().withProperty("app.cors.allowed-origins","http://localhost:5173")));
        var mixed=production();mixed.setActiveProfiles("prod","dev");assertThrows(IllegalStateException.class,()->ProductionGuard.validate(mixed));
    }
    MockEnvironment production(){var e=new MockEnvironment();e.setActiveProfiles("prod");return e.withProperty("app.auth.cookie-secure","true").withProperty("app.security.require-privileged-mfa","true").withProperty("server.ssl.enabled","true").withProperty("spring.jpa.hibernate.ddl-auto","validate").withProperty("management.endpoint.health.show-details","never").withProperty("management.endpoints.web.exposure.include","health").withProperty("app.auth.frontend-base-url","https://ledgerpilot.example").withProperty("app.cors.allowed-origins","https://ledgerpilot.example").withProperty("app.auth.cookie-same-site","Lax").withProperty("app.auth.jwt-secret",UUID.randomUUID().toString()).withProperty("app.documents.shared-secret",UUID.randomUUID().toString()).withProperty("spring.mail.host","smtp.example.org");}
}
