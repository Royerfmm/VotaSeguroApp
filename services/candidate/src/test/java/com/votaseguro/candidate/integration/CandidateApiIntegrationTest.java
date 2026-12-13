package com.votaseguro.candidate.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.votaseguro.candidate.adapter.out.persistence.TransactionLogJpaRepository;
import com.votaseguro.candidate.support.StubServices;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.hamcrest.Matchers;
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
import org.testcontainers.mysql.MySQLContainer;

/**
 * End-to-end test of the HTTP API against a real MySQL started by Testcontainers (requires Docker), with the
 * election service and the voter registry played by a stub HTTP server.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class CandidateApiIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4.13");

    static final StubServices STUBS = new StubServices();

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        registry.add("votaseguro.services.election-url", STUBS::url);
        registry.add("votaseguro.services.voter-registry-url", STUBS::url);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TransactionLogJpaRepository transactionLog;
    @Autowired
    private CircuitBreakerRegistry circuitBreakers;
    @Autowired
    private JdbcTemplate jdbc;
    @Value("${votaseguro.jwt.secret}")
    private String secret;

    private UUID election;

    @BeforeEach
    void setUp() {
        STUBS.reset();
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
        election = UUID.randomUUID();
        STUBS.electionStatus.put(election, "DRAFT");
        STUBS.voters.put("1712345675", true);
        STUBS.voters.put("0912345675", true);
        STUBS.voters.put("1750000000", false);
    }

    private ResultActions createList(String name, int number, String role) throws Exception {
        return mockMvc.perform(post("/v1/candidate-lists").header("Authorization", bearer(role))
                .header("X-Transaction-Id", "test-txn-0002")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"electionId":"%s","name":"%s","acronym":"mr","ballotNumber":%d,"color":"#c62828"}
                        """.formatted(election, name, number)));
    }

    private String listId(String name, int number) throws Exception {
        return JsonPath.read(createList(name, number, "ADMINISTRATOR").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions addCandidate(String listId, String nationalId, UUID position) throws Exception {
        return mockMvc.perform(post("/v1/candidate-lists/" + listId + "/candidates")
                .header("Authorization", bearer("ADMINISTRATOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nationalId\":\"%s\",\"positionId\":\"%s\"}".formatted(nationalId, position)));
    }

    @Test
    void anAdministratorBuildsListsAndCandidates() throws Exception {
        createList("Movimiento Renovacion", 1, "ADMINISTRATOR")
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Transaction-Id", "test-txn-0002"))
                .andExpect(jsonPath("$.acronym").value("MR"))
                .andExpect(jsonPath("$.color").value("#C62828"));
        assertThat(STUBS.transactionIds).contains("test-txn-0002");
        assertThat(transactionLog.findByTransactionId("test-txn-0002"))
                .anyMatch(entry -> entry.getOperation().equals("LIST_CREATE"));
        assertThat(jdbc.queryForObject("select transaction_id from candidate_lists where election_id = ?",
                String.class, election.toString())).isEqualTo("test-txn-0002");

        String list = JsonPath.read(mockMvc.perform(get("/v1/candidate-lists").param("electionId",
                        election.toString()).header("Authorization", bearer("ANALYST")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$[0].id");
        addCandidate(list, "1712345675", StubServices.RECTOR)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Ana Lucia Paredes Mora"))
                .andExpect(jsonPath("$.positionName").value("Rector"));
        mockMvc.perform(get("/v1/candidate-lists/" + list).header("Authorization", bearer("AUDITOR")))
                .andExpect(jsonPath("$.candidates", Matchers.hasSize(1)));
    }

    @Test
    void rulesAreReportedWithStableCodes() throws Exception {
        String list = listId("Lista A", 1);
        createList("lista a", 2, "ADMINISTRATOR").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_LIST_NAME"));
        createList("Lista B", 1, "ADMINISTRATOR").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_BALLOT_NUMBER"));
        addCandidate(list, "1712345675", StubServices.RECTOR).andExpect(status().isCreated());
        addCandidate(list, "0912345675", StubServices.RECTOR).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("POSITION_TAKEN"));
        addCandidate(list, "1712345675", StubServices.DEAN).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_CANDIDATE"));
        addCandidate(list, "1750000000", StubServices.DEAN).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CANDIDATE_VOTER_INACTIVE"));
        addCandidate(list, "0102030400", StubServices.DEAN).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CANDIDATE_NOT_REGISTERED_VOTER"));
        addCandidate(list, "1234567890", StubServices.DEAN).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_NATIONAL_ID"));
        addCandidate(list, "0912345675", UUID.randomUUID()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POSITION_NOT_FOUND"));
        mockMvc.perform(post("/v1/candidate-lists").header("Authorization", bearer("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\",\"ballotNumber\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mockMvc.perform(post("/v1/candidate-lists").header("Authorization", bearer("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Lista X\",\"ballotNumber\":5}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields[0]").value("electionId"));
    }

    @Test
    void theVoterRegistryBeingDownGivesA503() throws Exception {
        String list = listId("Lista A", 1);
        STUBS.registryFailing.set(true);

        addCandidate(list, "1712345675", StubServices.RECTOR).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("VOTER_REGISTRY_UNAVAILABLE"));
    }

    @Test
    void editsMovesRemovesAndDeletes() throws Exception {
        String list = listId("Lista A", 1);
        String candidate = JsonPath.read(addCandidate(list, "1712345675", StubServices.RECTOR)
                .andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(put("/v1/candidates/" + candidate).header("Authorization", bearer("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"positionId\":\"%s\"}".formatted(StubServices.DEAN)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.positionName").value("Dean"));
        mockMvc.perform(put("/v1/candidate-lists/" + list).header("Authorization", bearer("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Lista Azul\",\"ballotNumber\":3,\"color\":\"#1565C0\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Lista Azul"));
        mockMvc.perform(put("/v1/candidate-lists/" + list).header("Authorization", bearer("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Lista Roja\",\"ballotNumber\":3,\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONCURRENT_CHANGE"));
        mockMvc.perform(delete("/v1/candidates/" + candidate).header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/v1/candidate-lists/" + list).header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/v1/candidate-lists/" + list).header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CANDIDATE_LIST_NOT_FOUND"));
    }

    @Test
    void theBallotIsPublishedWhenTheElectionIsScheduled() throws Exception {
        String a = listId("Lista A", 1);
        String b = listId("Lista B", 2);
        addCandidate(b, "0912345675", StubServices.RECTOR).andExpect(status().isCreated());
        addCandidate(a, "1712345675", StubServices.RECTOR).andExpect(status().isCreated());

        mockMvc.perform(get("/v1/ballots/" + election).header("Authorization", bearer("VOTER")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BALLOT_NOT_PUBLISHED"));
        mockMvc.perform(get("/v1/ballots/" + election).header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isOk());

        STUBS.electionStatus.put(election, "OPEN");
        mockMvc.perform(get("/v1/ballots/" + election).header("Authorization", bearer("POLLING_OFFICER")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", Matchers.containsString("max-age=30")))
                .andExpect(jsonPath("$.sections[0].positionName").value("Rector"))
                .andExpect(jsonPath("$.sections[0].options[0].listName").value("Lista A"))
                .andExpect(jsonPath("$.sections[0].options[1].listName").value("Lista B"))
                .andExpect(jsonPath("$.sections[1].options", Matchers.hasSize(0)));
        createList("Lista C", 3, "ADMINISTRATOR").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ELECTION_NOT_EDITABLE"));
        mockMvc.perform(get("/v1/ballots/" + UUID.randomUUID()).header("Authorization", bearer("VOTER")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ELECTION_NOT_FOUND"));
    }

    @Test
    void rolesAreEnforced() throws Exception {
        createList("Lista A", 1, "ANALYST").andExpect(status().isForbidden());
        createList("Lista A", 1, "VOTER").andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/candidate-lists").param("electionId", election.toString())
                .header("Authorization", bearer("VOTER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/ballots/" + election)).andExpect(status().isUnauthorized());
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
