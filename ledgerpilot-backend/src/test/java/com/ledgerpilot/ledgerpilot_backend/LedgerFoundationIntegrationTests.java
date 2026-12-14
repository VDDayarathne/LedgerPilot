package com.ledgerpilot.ledgerpilot_backend;

import com.jayway.jsonpath.JsonPath;
import com.ledgerpilot.ledgerpilot_backend.authorization.Role;
import com.ledgerpilot.ledgerpilot_backend.identity.domain.UserAccount;
import com.ledgerpilot.ledgerpilot_backend.identity.persistence.UserRepository;
import com.ledgerpilot.ledgerpilot_backend.tenant.domain.*;
import com.ledgerpilot.ledgerpilot_backend.tenant.persistence.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class LedgerFoundationIntegrationTests {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired TenantRepository tenants;
    @Autowired MembershipRepository memberships;

    record Actor(String user, String tenant) {}
    Actor actor(Role role) {
        var user = new UserAccount(UUID.randomUUID() + "@example.test", "not-a-login-password", "Ledger tester");
        user.setEmailVerified(true); user = users.saveAndFlush(user);
        var tenant = tenants.saveAndFlush(new Tenant("Ledger test", "test-" + UUID.randomUUID()));
        memberships.saveAndFlush(new Membership(tenant, user, role));
        return new Actor(user.getId(), tenant.getId());
    }
    ResultActions call(Actor actor, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(jwt().jwt(j -> j.subject(actor.user()).claim("tid", actor.tenant()))));
    }
    MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) { return request.contentType(MediaType.APPLICATION_JSON).content(body); }
    String id(ResultActions result) throws Exception { return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id"); }
    String account(Actor a, String code, String type) throws Exception {
        return id(call(a, json(post("/api/v1/ledger/accounts"), "{\"code\":\"" + code + "\",\"name\":\"Account " + code + "\",\"type\":\"" + type + "\"}")).andExpect(status().isCreated()));
    }
    String period(Actor a, String start, String end) throws Exception {
        return id(call(a, json(post("/api/v1/ledger/periods"), "{\"name\":\"Financial period\",\"startDate\":\"" + start + "\",\"endDate\":\"" + end + "\"}")).andExpect(status().isCreated()));
    }
    String taxBody(String account, String rate, boolean recoverable) { return "{\"code\":\"VAT\",\"name\":\"Configured tax\",\"rate\":\"" + rate + "\",\"accountId\":\"" + account + "\",\"recoverable\":" + recoverable + "}"; }

    @Test void accountsAreTenantScopedAndCodesAreUniquePerTenant() throws Exception {
        var a = actor(Role.OWNER); var b = actor(Role.OWNER);
        String account = account(a, "1000", "ASSET");
        call(b, get("/api/v1/ledger/accounts/" + account)).andExpect(status().isNotFound());
        call(b, json(put("/api/v1/ledger/accounts/" + account), "{\"name\":\"Intrusion\",\"active\":false,\"version\":0}")).andExpect(status().isNotFound());
        call(b, get("/api/v1/ledger/accounts")).andExpect(jsonPath("$.totalElements").value(0));
        account(b, "1000", "ASSET");
        call(a, json(post("/api/v1/ledger/accounts"), "{\"code\":\"1000\",\"name\":\"Duplicate\",\"type\":\"ASSET\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_CODE_EXISTS"));
        call(a, get("/api/v1/ledger/summary")).andExpect(jsonPath("$.accounts").value(1)).andExpect(jsonPath("$.currency").value("LKR"));
    }

    @Test void permissionsAndMembershipSuspensionAreEnforcedAtEveryRequest() throws Exception {
        var accountant = actor(Role.ACCOUNTANT); account(accountant, "5000", "EXPENSE");
        var viewer = actor(Role.VIEWER);
        call(viewer, get("/api/v1/ledger/summary")).andExpect(status().isOk()).andExpect(jsonPath("$.canManage").value(false));
        call(viewer, json(post("/api/v1/ledger/accounts"), "{\"code\":\"1\",\"name\":\"Denied\",\"type\":\"ASSET\"}")).andExpect(status().isForbidden());
        for (var role : List.of(Role.ADMIN, Role.EMPLOYEE, Role.APPROVER)) {
            var denied = actor(role);
            call(denied, get("/api/v1/ledger/accounts")).andExpect(status().isForbidden());
            call(denied, get("/api/v1/ledger/periods")).andExpect(status().isForbidden());
            call(denied, get("/api/v1/ledger/tax-codes")).andExpect(status().isForbidden());
        }
        var membership = memberships.findByTenantIdAndUserId(accountant.tenant(), accountant.user()).orElseThrow();
        membership.setStatus(MembershipStatus.SUSPENDED); memberships.saveAndFlush(membership);
        call(accountant, get("/api/v1/ledger/summary")).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/ledger/accounts")).andExpect(status().isUnauthorized());
    }

    @Test void inputValidationSearchAndStaleEditsAreControlled() throws Exception {
        var a = actor(Role.OWNER); String id = account(a, "5000", "EXPENSE");
        call(a, json(post("/api/v1/ledger/accounts"), "{\"code\":\"5001\",\"name\":\"Injected\",\"type\":\"ASSET\",\"tenantId\":\"foreign\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        call(a, json(post("/api/v1/ledger/accounts"), "{\"code\":\"bad code\",\"name\":\" \",\"type\":\"EXPENSE\"}")).andExpect(status().isBadRequest());
        call(a, get("/api/v1/ledger/accounts").param("size", "201")).andExpect(status().isUnprocessableEntity());
        call(a, get("/api/v1/ledger/accounts").param("q", "%")).andExpect(jsonPath("$.totalElements").value(0));
        call(a, get("/api/v1/ledger/accounts").param("q", "500").param("type", "EXPENSE")).andExpect(jsonPath("$.totalElements").value(1));
        call(a, json(put("/api/v1/ledger/accounts/" + id), "{\"name\":\"Travel\",\"active\":false,\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        call(a, json(put("/api/v1/ledger/accounts/" + id), "{\"name\":\"Stale\",\"active\":true,\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
        call(a, get("/api/v1/ledger/summary")).andExpect(jsonPath("$.activeAccounts").value(0));
        call(a, get("/api/v1/audit-events")).andExpect(jsonPath("$.content[?(@.action == 'ACCOUNT_UPDATED')]").isNotEmpty());
    }

    @Test void periodsEnforceInclusiveBoundariesClosureAndAuditedReopening() throws Exception {
        var a = actor(Role.OWNER); var other = actor(Role.OWNER);
        String id = period(a, "2026-01-01", "2026-01-31");
        period(a, "2026-02-01", "2026-02-28");
        period(other, "2026-01-01", "2026-01-31");
        call(a, json(post("/api/v1/ledger/periods"), "{\"name\":\"Overlap\",\"startDate\":\"2026-01-31\",\"endDate\":\"2026-02-01\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PERIOD_OVERLAP"));
        call(a, json(post("/api/v1/ledger/periods"), "{\"name\":\"Backwards\",\"startDate\":\"2026-04-30\",\"endDate\":\"2026-04-01\"}"))
                .andExpect(status().isUnprocessableEntity());
        call(a, get("/api/v1/ledger/periods/check").param("date", "2026-01-31")).andExpect(status().isOk());
        call(a, json(patch("/api/v1/ledger/periods/" + id), "{\"closed\":true,\"reason\":\"Month-end review complete\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.closed").value(true));
        call(a, get("/api/v1/ledger/periods/check").param("date", "2026-01-31"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PERIOD_CLOSED"));
        call(a, get("/api/v1/ledger/periods/check").param("date", "2026-04-01")).andExpect(status().isUnprocessableEntity());
        call(other, json(patch("/api/v1/ledger/periods/" + id), "{\"closed\":false,\"reason\":\"Attempt\",\"version\":1}"))
                .andExpect(status().isNotFound());
        call(a, json(patch("/api/v1/ledger/periods/" + id), "{\"closed\":false,\"reason\":\" \",\"version\":1}")).andExpect(status().isBadRequest());
        call(a, json(patch("/api/v1/ledger/periods/" + id), "{\"closed\":false,\"reason\":\"Correction review authorized\",\"version\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        call(a, get("/api/v1/ledger/periods/check").param("date", "2026-01-01")).andExpect(status().isOk());
        call(a, get("/api/v1/audit-events")).andExpect(jsonPath("$.content[?(@.action == 'PERIOD_REOPENED')]").isNotEmpty());
    }

    @Test void taxRatesMappingsAndDeactivationPreserveLedgerInvariants() throws Exception {
        var a = actor(Role.OWNER); var b = actor(Role.OWNER);
        String asset = account(a, "1400", "ASSET"), liability = account(a, "2100", "LIABILITY"), foreign = account(b, "1400", "ASSET");
        call(a, json(post("/api/v1/ledger/tax-codes"), taxBody(foreign, "18", true))).andExpect(status().isNotFound());
        call(a, json(post("/api/v1/ledger/tax-codes"), taxBody(liability, "18", true))).andExpect(status().isUnprocessableEntity());
        call(a, json(post("/api/v1/ledger/tax-codes"), taxBody(asset, "100.0001", true))).andExpect(status().isUnprocessableEntity());
        call(a, json(post("/api/v1/ledger/tax-codes"), taxBody(asset, "18.00001", true))).andExpect(status().isBadRequest());
        String tax = id(call(a, json(post("/api/v1/ledger/tax-codes"), taxBody(asset, "18.1250", true)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.rate").value("18.1250")));
        call(a, json(put("/api/v1/ledger/accounts/" + asset), "{\"name\":\"Input tax\",\"active\":false,\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_IN_USE"));
        call(b, json(patch("/api/v1/ledger/tax-codes/" + tax), "{\"active\":false,\"version\":0}")).andExpect(status().isNotFound());
        call(a, json(patch("/api/v1/ledger/tax-codes/" + tax), "{\"active\":false,\"version\":0}")).andExpect(status().isOk());
        call(a, json(put("/api/v1/ledger/accounts/" + asset), "{\"name\":\"Input tax\",\"active\":false,\"version\":0}")).andExpect(status().isOk());
        call(a, json(patch("/api/v1/ledger/tax-codes/" + tax), "{\"active\":true,\"version\":1}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
        call(b, get("/api/v1/ledger/tax-codes")).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test void concurrentPeriodCreationHasOneWinner() throws Exception {
        var a = actor(Role.OWNER);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Integer> create = () -> {
                start.await();
                return call(a, json(post("/api/v1/ledger/periods"), "{\"name\":\"Concurrent\",\"startDate\":\"2026-05-01\",\"endDate\":\"2026-05-31\"}"))
                        .andReturn().getResponse().getStatus();
            };
            var first = pool.submit(create); var second = pool.submit(create); start.countDown();
            var results = new ArrayList<>(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)));
            Collections.sort(results); assertEquals(List.of(201, 409), results);
        }
        call(a, get("/api/v1/ledger/periods")).andExpect(jsonPath("$.totalElements").value(1));
    }
}
