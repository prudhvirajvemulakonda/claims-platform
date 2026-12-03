package com.claimsplatform.claims.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.jayway.jsonpath.JsonPath;

/** Security and error mapping through the real filter chain (MockMvc) against real PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ApiSecurityIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    /** Generated per run; never a real or committed password. */
    static final String PASSWORD = UUID.randomUUID().toString();

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    String claimantA;
    String claimantB;
    String officer;
    UUID policyOfA;

    @BeforeEach
    void users() {
        String hash = passwordEncoder.encode(PASSWORD);
        claimantA = user("CLAIMANT", hash);
        claimantB = user("CLAIMANT", hash);
        officer = user("CLAIMS_OFFICER", hash);
        policyOfA = UUID.randomUUID();
        jdbc.update("""
                insert into policy (id, policy_number, holder_id, market, line, currency)
                select ?, ?, id, 'SG', 'MOTOR', 'SGD' from app_user where username = ?
                """, policyOfA, "POL-" + policyOfA, claimantA);
    }

    @Test
    void noCredentialsIs401ProblemWithoutBasicChallenge() throws Exception {
        mvc.perform(get("/api/claimant/claims"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    void wrongPasswordIs401WithoutBasicChallenge() throws Exception {
        mvc.perform(get("/api/claimant/claims").header(HttpHeaders.AUTHORIZATION, basic(claimantA, "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    void claimantCannotCallStaffApis() throws Exception {
        mvc.perform(get("/api/staff/workload").header(HttpHeaders.AUTHORIZATION, basic(claimantA)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void anotherClaimantsClaimIs404ForReadsAndCommands() throws Exception {
        String claimId = submitClaimAsA();

        mvc.perform(get("/api/claimant/claims/" + claimId).header(HttpHeaders.AUTHORIZATION, basic(claimantB)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(post("/api/claimant/claims/" + claimId + "/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, basic(claimantB))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());

        // The owner still sees it, unchanged.
        mvc.perform(get("/api/claimant/claims/" + claimId).header(HttpHeaders.AUTHORIZATION, basic(claimantA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    @Test
    void wrongStatusMoveIs409() throws Exception {
        String claimId = submitClaimAsA();
        mvc.perform(post("/api/staff/claims/" + claimId + "/pick-up")
                        .header(HttpHeaders.AUTHORIZATION, basic(officer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"initialReserve\":{\"amount\":5000,\"currency\":\"SGD\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"));

        // CLOSE is only allowed from APPROVED.
        mvc.perform(post("/api/staff/claims/" + claimId + "/close")
                        .header(HttpHeaders.AUTHORIZATION, basic(officer))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void postWithoutJsonContentTypeIsRejected() throws Exception {
        String claimId = submitClaimAsA();

        mvc.perform(post("/api/claimant/claims/" + claimId + "/withdraw")
                        .header(HttpHeaders.AUTHORIZATION, basic(claimantA))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).content("note=x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void meReturnsTheLoggedInUsersRole() throws Exception {
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, basic(claimantA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(claimantA))
                .andExpect(jsonPath("$.role").value("CLAIMANT"));
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, basic(officer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CLAIMS_OFFICER"));
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staffClaimDetailIsForStaffOnly() throws Exception {
        String claimId = submitClaimAsA();

        mvc.perform(get("/api/staff/claims/" + claimId).header(HttpHeaders.AUTHORIZATION, basic(claimantA)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/staff/claims/" + claimId).header(HttpHeaders.AUTHORIZATION, basic(officer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.history.length()").value(1));
    }

    @Test
    void claimantSeesOnlyOwnPolicies() throws Exception {
        mvc.perform(get("/api/claimant/policies").header(HttpHeaders.AUTHORIZATION, basic(claimantA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(policyOfA.toString()));
        mvc.perform(get("/api/claimant/policies").header(HttpHeaders.AUTHORIZATION, basic(claimantB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // --- helpers --------------------------------------------------------------------------------

    private String submitClaimAsA() throws Exception {
        String body = """
                {"policyId":"%s","incidentDate":"%s","description":"Hit a bollard"}
                """.formatted(policyOfA, LocalDate.now().minusDays(1));
        String response = mvc.perform(post("/api/claimant/claims")
                        .header(HttpHeaders.AUTHORIZATION, basic(claimantA))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outstandingReserve").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String user(String role, String passwordHash) {
        String username = role.toLowerCase() + "-" + UUID.randomUUID();
        jdbc.update("insert into app_user (id, username, password_hash, role, market) values (?, ?, ?, ?, 'SG')",
                UUID.randomUUID(), username, passwordHash, role);
        return username;
    }

    private static String basic(String username) {
        return basic(username, PASSWORD);
    }

    private static String basic(String username, String password) {
        return "Basic " + Base64.getEncoder()
                .encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
    }
}
