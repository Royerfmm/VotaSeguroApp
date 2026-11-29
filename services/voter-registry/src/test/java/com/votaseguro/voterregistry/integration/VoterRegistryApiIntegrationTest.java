package com.votaseguro.voterregistry.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import com.votaseguro.voterregistry.adapter.out.persistence.TransactionLogJpaRepository;
import com.votaseguro.voterregistry.application.port.out.PollingPlaceRepositoryPort;
import com.votaseguro.voterregistry.application.port.out.VoterRepositoryPort;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.ContactInfo;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.PollingPlace;
import com.votaseguro.voterregistry.domain.model.Residence;
import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.support.StubServices;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * End-to-end test of the HTTP API against a real PostgreSQL started by Testcontainers (requires Docker), with
 * the auth and voting district services played by a stub HTTP server.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class VoterRegistryApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    static final StubServices STUBS = new StubServices();

    private static final String EXISTING_VOTER = "0912345675";

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        STUBS.properties().forEach((key, value) -> registry.add(key, () -> value));
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PollingPlaceRepositoryPort pollingPlaces;
    @Autowired
    private VoterRepositoryPort voters;
    @Autowired
    private TransactionLogJpaRepository transactionLog;
    @Autowired
    private CircuitBreakerRegistry circuitBreakers;
    @Value("${votaseguro.jwt.secret}")
    private String secret;

    @BeforeEach
    void seed() {
        STUBS.reset();
        // The failure test opens the auth circuit on purpose; every test starts with closed circuits.
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
        if (!pollingPlaces.existsByCode("PP-UIO-001")) {
            pollingPlaces.save(new PollingPlace(UUID.randomUUID(), "PP-UIO-001", "Central School", "Main Street 1",
                    "Quito", "Pichincha"));
        }
        if (!voters.existsByNationalId(new NationalId(EXISTING_VOTER))) {
            Instant now = Instant.now();
            voters.save(new Voter(UUID.randomUUID(), new NationalId(EXISTING_VOTER), "Carlos", "Benitez",
                    LocalDate.of(1988, 7, 2), new ContactInfo("carlos@example.com", "0991234567"),
                    new Residence("090150", "Av. 9 de Octubre", null, "100", null), "FCA",
                    pollingPlaces.findByCode("PP-UIO-001").orElseThrow(), 4, true, AccountStatus.CREATED, null, now,
                    now));
        }
    }

    private static String voterJson(String nationalId, String email, String parishCode) {
        return """
                {"nationalId":"%s","firstName":"Maria","lastName":"Andrade","birthDate":"1995-03-14",
                 "email":"%s","phone":"0991234567","facultyCode":"FICA",
                 "residence":{"parishCode":"%s","mainStreet":"Av. America","secondaryStreet":"Bolivia",
                              "houseNumber":"N24-15","reference":"Edificio azul"}}
                """.formatted(nationalId, email, parishCode);
    }

    @Test
    void registrationCreatesTheLoginAccountWithTheAdministratorToken() throws Exception {
        String admin = bearer("admin", "ADMINISTRATOR");
        mockMvc.perform(post("/v1/voters").header("Authorization", admin)
                        .header("X-Transaction-Id", "it-register-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(voterJson("1712345675", "Maria@Example.com", "170150")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/v1/voters/by-national-id/1712345675"))
                .andExpect(jsonPath("$.accountStatus").value("CREATED"))
                .andExpect(jsonPath("$.email").value("maria@example.com"))
                .andExpect(jsonPath("$.address").value("Av. America N24-15 y Bolivia"))
                .andExpect(jsonPath("$.residence.parishCode").value("170150"))
                .andExpect(jsonPath("$.pollingPlace").isEmpty())
                .andExpect(jsonPath("$.active").value(true));

        List<StubServices.Call> created = STUBS.callsTo("POST", "/v1/auth/accounts");
        assertThat(created).singleElement().satisfies(call -> {
            assertThat(call.authorization()).isEqualTo(admin);
            assertThat(call.transactionId()).isEqualTo("it-register-0001");
            assertThat(call.body()).contains("\"fullName\":\"Maria Andrade\"").contains("maria@example.com");
        });
        assertThat(transactionLog.findByTransactionId("it-register-0001"))
                .extracting(entry -> entry.getOperation())
                .contains("VOTER_REGISTER", "ACCOUNT_REQUEST");

        mockMvc.perform(post("/v1/voters").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(voterJson("1712345675", "maria@example.com", "170150")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_VOTER"));
    }

    @Test
    void voterIsKeptWhenAuthIsDownAndTheAccountCanBeRetried() throws Exception {
        STUBS.failingAccounts.add("1722334453");
        String admin = bearer("admin", "ADMINISTRATOR");
        mockMvc.perform(post("/v1/voters").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(voterJson("1722334453", "ana@example.com", "170157")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountStatus").value("FAILED"));
        assertThat(STUBS.callsTo("POST", "/v1/auth/accounts")).hasSize(3);

        STUBS.failingAccounts.clear();
        mockMvc.perform(post("/v1/voters/1722334453/account").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountStatus").value("CREATED"));
    }

    @Test
    void businessRulesReturn422WithEveryIssue() throws Exception {
        mockMvc.perform(post("/v1/voters").header("Authorization", bearer("admin", "ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(voterJson("1712345676", "a@example.com", "999999")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_NATIONAL_ID"))
                .andExpect(jsonPath("$.issues[?(@.field == 'parishCode')].code").value("UNKNOWN_PARISH"));
    }

    @Test
    void missingFieldsReturn400() throws Exception {
        mockMvc.perform(post("/v1/voters").header("Authorization", bearer("admin", "ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields").isArray());
    }

    @Test
    void administratorSearchesByNameNationalIdAndFaculty() throws Exception {
        String admin = bearer("admin", "ADMINISTRATOR");
        mockMvc.perform(get("/v1/voters?query=benit").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].nationalId").value(EXISTING_VOTER));
        mockMvc.perform(get("/v1/voters?query=09123").header("Authorization", admin))
                .andExpect(jsonPath("$.items[0].lastName").value("Benitez"));
        mockMvc.perform(get("/v1/voters?facultyCode=fca&page=0&size=10").header("Authorization", admin))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.items[*].facultyCode").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("FCA"))));
        mockMvc.perform(get("/v1/voters?query=nadie%25").header("Authorization", admin))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void administratorEditsVoterAndAuthProfileFollows() throws Exception {
        String admin = bearer("admin", "ADMINISTRATOR");
        String body = """
                {"firstName":"Carlos Andres","lastName":"Benitez","birthDate":"1988-07-02",
                 "email":"carlos.benitez@uce.edu.ec","phone":"0987654321","facultyCode":"FCM",
                 "residence":{"parishCode":"090150","mainStreet":"Av. Quito","houseNumber":"12"},
                 "pollingPlaceCode":"PP-UIO-001","tableNumber":5}
                """;
        mockMvc.perform(put("/v1/voters/" + EXISTING_VOTER).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Carlos Andres"))
                .andExpect(jsonPath("$.facultyCode").value("FCM"))
                .andExpect(jsonPath("$.tableNumber").value(5));
        assertThat(STUBS.callsTo("PUT", "/v1/auth/accounts/" + EXISTING_VOTER + "/profile")).singleElement()
                .satisfies(call -> assertThat(call.body()).contains("carlos.benitez@uce.edu.ec"));

        mockMvc.perform(patch("/v1/voters/" + EXISTING_VOTER + "/status").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        assertThat(STUBS.callsTo("PATCH", "/v1/auth/accounts/" + EXISTING_VOTER + "/status")).hasSize(1);

        mockMvc.perform(patch("/v1/voters/" + EXISTING_VOTER + "/status").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void pollingOfficerFindsVoterByNationalIdAndLookupIsRecorded() throws Exception {
        mockMvc.perform(get("/v1/voters/by-national-id/" + EXISTING_VOTER)
                        .header("Authorization", bearer("officer", "POLLING_OFFICER"))
                        .header("X-Transaction-Id", "it-lookup-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Benitez"))
                .andExpect(jsonPath("$.active").value(true));

        assertThat(transactionLog.findByTransactionId("it-lookup-0001")).singleElement()
                .satisfies(entry -> {
                    assertThat(entry.getOperation()).isEqualTo("VOTER_LOOKUP");
                    assertThat(entry.getPerformedBy()).isEqualTo("officer");
                });
    }

    @Test
    void unknownNationalIdReturns404() throws Exception {
        mockMvc.perform(get("/v1/voters/by-national-id/1750000000")
                        .header("Authorization", bearer("officer", "POLLING_OFFICER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("VOTER_NOT_FOUND"));
    }

    @Test
    void voterReadsAndUpdatesOwnContactData() throws Exception {
        String token = bearer(EXISTING_VOTER, "VOTER");
        mockMvc.perform(get("/v1/voters/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nationalId").value(EXISTING_VOTER))
                .andExpect(jsonPath("$.pollingPlace.name").value("Central School"));

        mockMvc.perform(patch("/v1/voters/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"carlos.new@example.com\",\"phone\":\"0987654321\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("carlos.new@example.com"))
                .andExpect(jsonPath("$.phone").value("0987654321"));
    }

    @Test
    void dryRunReportsRowErrorsAndSavesNothing() throws Exception {
        String csv = """
                cedula;nombres;apellidos;fecha_nacimiento;correo;telefono;codigo_parroquia;calle_principal;codigo_facultad
                0503119026;Ana;Torres;17/05/2004;ana@uce.edu.ec;0991234567;170150;Av. America;FICA
                0503119026;Ana;Torres;17/05/2004;ana@uce.edu.ec;0991234567;170150;Av. America;FICA
                1712345676;Luis;Mora;2015-01-01;luis-at-uce;;999999;;XYZ
                %s;Carlos;Benitez;1988-07-02;c@uce.edu.ec;;090150;Av. Quito;
                """.formatted(EXISTING_VOTER);
        mockMvc.perform(multipart("/v1/voters/imports").file(csvFile("votantes.csv", csv)).param("dryRun", "true")
                        .header("Authorization", bearer("admin", "ADMINISTRATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.totalRows").value(4))
                .andExpect(jsonPath("$.importedRows").value(1))
                .andExpect(jsonPath("$.rejectedRows").value(3))
                .andExpect(jsonPath("$.errors[?(@.line == 3)].code").value("DUPLICATE_IN_FILE"))
                .andExpect(jsonPath("$.errors[?(@.line == 5)].code").value("DUPLICATE_VOTER"))
                .andExpect(jsonPath("$.errors[?(@.line == 4 && @.field == 'birthDate')].code")
                        .value("UNDERAGE_VOTER"))
                .andExpect(jsonPath("$.errors[?(@.line == 4 && @.field == 'facultyCode')].code")
                        .value("UNKNOWN_FACULTY"));

        assertThat(voters.existsByNationalId(new NationalId("0503119026"))).isFalse();
        assertThat(STUBS.callsTo("POST", "/v1/auth/accounts")).isEmpty();
    }

    @Test
    void templateImportRegistersVotersAndCreatesAccountsInTheBackground() throws Exception {
        String admin = bearer("admin", "ADMINISTRATOR");
        byte[] template = mockMvc.perform(get("/v1/voters/imports/template?format=xlsx").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("plantilla_votantes.xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        MockMultipartFile file = new MockMultipartFile("file", "plantilla_votantes.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", template);

        String response = mockMvc.perform(multipart("/v1/voters/imports").file(file).header("Authorization", admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedRows").value(1))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andReturn().getResponse().getContentAsString();
        String importId = JsonPath.read(response, "$.id");

        long created = 0;
        for (int attempt = 0; attempt < 50 && created == 0; attempt++) {
            Thread.sleep(100);
            String report = mockMvc.perform(get("/v1/voters/imports/" + importId).header("Authorization", admin))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            created = ((Number) JsonPath.read(report, "$.accounts.created")).longValue();
        }
        assertThat(created).isEqualTo(1);
        assertThat(STUBS.callsTo("POST", "/v1/auth/accounts")).singleElement()
                .satisfies(call -> assertThat(call.authorization()).isEqualTo(admin));
        assertThat(voters.findByNationalId(new NationalId("1715034284")).orElseThrow().residence().parishCode())
                .isEqualTo("170150");
    }

    @Test
    void unsupportedOrIncompleteFilesAreRejected() throws Exception {
        String admin = bearer("admin", "ADMINISTRATOR");
        mockMvc.perform(multipart("/v1/voters/imports")
                        .file(new MockMultipartFile("file", "votantes.pdf", "application/pdf", new byte[]{1, 2}))
                        .header("Authorization", admin))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));
        mockMvc.perform(multipart("/v1/voters/imports").file(csvFile("votantes.txt", "cedula,nombres\n1715034284,Ana\n"))
                        .header("Authorization", admin))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IMPORT_FILE_INVALID"))
                .andExpect(jsonPath("$.missingColumns").isArray());
    }

    @Test
    void rolesAreEnforced() throws Exception {
        mockMvc.perform(get("/v1/voters")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/voters").header("Authorization", bearer("officer", "POLLING_OFFICER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/v1/voters").header("Authorization", bearer(EXISTING_VOTER, "VOTER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/v1/voters/" + EXISTING_VOTER).header("Authorization", bearer("analyst", "ANALYST"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/voters/imports/template").header("Authorization", bearer("officer", "POLLING_OFFICER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/voters/by-national-id/" + EXISTING_VOTER)
                        .header("Authorization", bearer(EXISTING_VOTER, "VOTER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/voters/me").header("Authorization", bearer("admin", "ADMINISTRATOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() throws Exception {
        mockMvc.perform(get("/v1/voters").header("Authorization", bearer("admin", "ADMINISTRATOR", "someone-else")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private static MockMultipartFile csvFile(String name, String content) {
        return new MockMultipartFile("file", name, "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }

    private String bearer(String username, String role) {
        return bearer(username, role, "votaseguro-auth");
    }

    private String bearer(String username, String role, String issuer) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(5, ChronoUnit.MINUTES))
                .claim("username", username)
                .claim("roles", List.of(role))
                .build();
        String token = new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return "Bearer " + token;
    }
}
