package com.votaseguro.election.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.votaseguro.election.adapter.out.persistence.TransactionLogJpaRepository;
import com.votaseguro.election.application.port.in.AdvanceElectionStatusUseCase;
import com.votaseguro.election.support.StubVotingDistrict;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * End-to-end test of the HTTP API against a real PostgreSQL started by Testcontainers (requires Docker), with
 * the voting district service played by a stub HTTP server.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ElectionApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    static final StubVotingDistrict STUB = new StubVotingDistrict();

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        registry.add("votaseguro.services.voting-district-url", STUB::url);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TransactionLogJpaRepository transactionLog;
    @Autowired
    private CircuitBreakerRegistry circuitBreakers;
    @Autowired
    private AdvanceElectionStatusUseCase advanceStatus;
    @Autowired
    private JdbcTemplate jdbc;
    @Value("${votaseguro.jwt.secret}")
    private String secret;

    @BeforeEach
    void reset() {
        STUB.reset();
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    private static final LocalDate NEXT_WEEK = LocalDate.now().plusDays(7);

    private static String electionJson(String code, String scope, String faculty, LocalDate date) {
        return """
                {"code":"%s","name":"Student council","description":"Annual election","scope":"%s",
                 "facultyCode":%s,"votingDate":"%s","positions":[{"name":"President"},{"name":"Secretary"}]}
                """.formatted(code, scope, faculty == null ? "null" : "\"" + faculty + "\"", date);
    }

    private static String uniqueCode() {
        return "E-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private ResultActions create(String json, String role) throws Exception {
        return mockMvc.perform(post("/v1/elections").header("Authorization", bearer(role))
                .header("X-Transaction-Id", "test-txn-0001")
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String createDraft() throws Exception {
        String body = create(electionJson(uniqueCode(), "UNIVERSITY", null, NEXT_WEEK),
                "ADMINISTRATOR").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void anAdministratorCreatesAFacultyElection() throws Exception {
        String code = uniqueCode();

        create(electionJson(code.toLowerCase(), "FACULTY", "FICA", NEXT_WEEK),
                "ADMINISTRATOR")
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Transaction-Id", "test-txn-0001"))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.facultyCode").value("FICA"))
                .andExpect(jsonPath("$.positions[1].name").value("Secretary"))
                .andExpect(jsonPath("$.positions[1].displayOrder").value(2));

        assertThat(STUB.transactionIds).contains("test-txn-0001");
        assertThat(transactionLog.findByTransactionId("test-txn-0001"))
                .anyMatch(entry -> entry.getOperation().equals("ELECTION_CREATE"));
        assertThat(jdbc.queryForObject("select transaction_id from elections where code = ?", String.class, code))
                .isEqualTo("test-txn-0001");
    }

    @Test
    void rulesAreReportedWithStableCodes() throws Exception {
        String code = uniqueCode();
        create(electionJson(code, "UNIVERSITY", null, NEXT_WEEK), "ADMINISTRATOR")
                .andExpect(status().isCreated());

        create(electionJson(code, "UNIVERSITY", null, NEXT_WEEK), "ADMINISTRATOR")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ELECTION_CODE"));
        create(electionJson(uniqueCode(), "UNIVERSITY", null, LocalDate.now().minusDays(1)), "ADMINISTRATOR")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_ELECTION_DATES"));
        create(electionJson(uniqueCode(), "FACULTY", "NOPE", NEXT_WEEK),
                "ADMINISTRATOR")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("UNKNOWN_FACULTY"));
        create("{\"name\":\"x\"}", "ADMINISTRATOR")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        create(electionJson(null, "UNIVERSITY", null, NEXT_WEEK)
                .replace("\"code\":\"null\",", ""), "ADMINISTRATOR")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0]").value("code"));
    }

    @Test
    void theVotingDistrictBeingDownGivesA503() throws Exception {
        STUB.failing.set(true);

        create(electionJson(uniqueCode(), "FACULTY", "FICA", NEXT_WEEK),
                "ADMINISTRATOR")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("CATALOG_SERVICE_UNAVAILABLE"));
    }

    @Test
    void rolesAreEnforced() throws Exception {
        String json = electionJson(uniqueCode(), "UNIVERSITY", null, NEXT_WEEK);
        create(json, "ANALYST").andExpect(status().isForbidden());
        create(json, "VOTER").andExpect(status().isForbidden());
        mockMvc.perform(post("/v1/elections").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/elections").header("Authorization", bearer("VOTER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/elections").header("Authorization", bearer("AUDITOR")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v1/elections/current").header("Authorization", bearer("VOTER")))
                .andExpect(status().isOk());
    }

    @Test
    void editsSchedulesAndRunsTheLifeCycle() throws Exception {
        String id = createDraft();
        String before = mockMvc.perform(get("/v1/elections/" + id).header("Authorization", bearer("ADMINISTRATOR")))
                .andReturn().getResponse().getContentAsString();
        String presidentId = JsonPath.read(before, "$.positions[0].id");

        String body = mockMvc.perform(put("/v1/elections/" + id).header("Authorization", bearer("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(electionJson("IGNORED", "UNIVERSITY", null, NEXT_WEEK.plusDays(1))
                                .replace("\"Student council\"", "\"Rector 2027\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Rector 2027"))
                .andExpect(jsonPath("$.votingDate").value(NEXT_WEEK.plusDays(1).toString()))
                .andExpect(jsonPath("$.positions[0].id").value(presidentId))
                .andReturn().getResponse().getContentAsString();
        int version = JsonPath.read(body, "$.version");

        String stale = electionJson("IGNORED", "UNIVERSITY", null, NEXT_WEEK.plusDays(1))
                .replace("}", ",\"version\":" + (version - 1) + "}");
        mockMvc.perform(put("/v1/elections/" + id).header("Authorization", bearer("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(stale))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ELECTION_MODIFIED"));

        action(id, "schedule").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCHEDULED"));
        action(id, "schedule").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
        action(id, "open").andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/elections/current").header("Authorization", bearer("POLLING_OFFICER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + id + "')]", hasSize(1)));

        // Move the window to the past by hand, as if the start time had arrived.
        jdbc.update("update elections set starts_at = now() - interval '1 minute', ends_at = now() + interval "
                + "'1 hour' where id = ?::uuid", id);
        advanceStatus.advance();
        mockMvc.perform(get("/v1/elections/" + id).header("Authorization", bearer("VOTER")))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.editable").value(false));
        action(id, "close").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    void searchesByStatusAndText() throws Exception {
        String id = createDraft();
        action(id, "cancel").andExpect(status().isOk());

        mockMvc.perform(get("/v1/elections").param("status", "CANCELLED").param("query", "council")
                        .header("Authorization", bearer("ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id == '" + id + "')]", hasSize(1)));
        mockMvc.perform(get("/v1/elections").param("status", "BOGUS").header("Authorization", bearer("ANALYST")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mockMvc.perform(get("/v1/elections/" + UUID.randomUUID()).header("Authorization", bearer("ANALYST")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ELECTION_NOT_FOUND"));
    }

    private ResultActions action(String id, String action) throws Exception {
        return mockMvc.perform(post("/v1/elections/" + id + "/" + action)
                .header("Authorization", bearer("ADMINISTRATOR")));
    }

    private String bearer(String role) {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("votaseguro-auth")
                .subject(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(5, ChronoUnit.MINUTES))
                .claim("username", "admin")
                .claim("roles", List.of(role))
                .build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                claims)).getTokenValue();
    }
}
