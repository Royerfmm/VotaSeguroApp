package com.votaseguro.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.votaseguro.auth.adapter.out.persistence.TransactionLogEntity;
import com.votaseguro.auth.adapter.out.persistence.TransactionLogJpaRepository;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.config.MessagingConfig;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.UserAccount;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

/**
 * End-to-end test of the HTTP API against real PostgreSQL and RabbitMQ started by Testcontainers
 * (requires Docker).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class AuthApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:4.3.8-management");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserAccountRepositoryPort accounts;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private TransactionLogJpaRepository transactionLog;
    @Autowired
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void createAccounts() {
        createIfMissing("admin", "Admin123!", Role.ADMINISTRATOR);
        createIfMissing("officer", "Officer123!", Role.POLLING_OFFICER);
    }

    private void createIfMissing(String username, String password, Role role) {
        if (!accounts.existsByUsername(username)) {
            accounts.save(UserAccount.of(UUID.randomUUID(), username, passwordEncoder.encode(password), role, true));
        }
    }

    private String login(String username, String password, String clientType) throws Exception {
        String body = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password
                                + "\",\"clientType\":\"" + clientType + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private void logout(String token) throws Exception {
        mockMvc.perform(post("/v1/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void loginReturnsTokenBoundToSessionAndRecordsTransaction() throws Exception {
        String body = mockMvc.perform(post("/v1/auth/login")
                        .header("X-Transaction-Id", "it-login-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin123!\",\"clientType\":\"WEB\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Transaction-Id", "it-login-0001"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.roles[0]").value("ADMINISTRATOR"))
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(body, "$.accessToken");
        String sessionId = JsonPath.read(body, "$.sessionId");
        mockMvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.sessionId").value(sessionId))
                .andExpect(jsonPath("$.roles[0]").value("ADMINISTRATOR"));
        mockMvc.perform(get("/v1/auth/sessions/current").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.clientType").value("WEB"));

        List<TransactionLogEntity> entries = transactionLog.findByTransactionId("it-login-0001");
        assertThat(entries).singleElement().satisfies(entry -> {
            assertThat(entry.getOperation()).isEqualTo("LOGIN");
            assertThat(entry.getOutcome()).isEqualTo("SUCCESS");
        });
        logout(token);
    }

    @Test
    void officerCannotOpenASecondDesktopSessionUntilTheFirstEnds() throws Exception {
        String first = login("officer", "Officer123!", "DESKTOP");

        mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"officer\",\"password\":\"Officer123!\",\"clientType\":\"DESKTOP\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_ALREADY_ACTIVE"));

        mockMvc.perform(post("/v1/auth/sessions/current/heartbeat").header("Authorization", "Bearer " + first))
                .andExpect(status().isNoContent());
        String refreshed = JsonPath.read(mockMvc.perform(
                        post("/v1/auth/sessions/current/refresh").header("Authorization", "Bearer " + first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        mockMvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + refreshed))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("officer"));
        logout(refreshed);

        mockMvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + first))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SESSION_ENDED"));
        logout(login("officer", "Officer123!", "DESKTOP"));
    }

    @Test
    void administratorClosesTheSessionOfAnOfficer() throws Exception {
        String admin = login("admin", "Admin123!", "WEB");
        String officer = login("officer", "Officer123!", "DESKTOP");

        mockMvc.perform(get("/v1/auth/accounts/officer").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openSessions[0].clientType").value("DESKTOP"));
        mockMvc.perform(delete("/v1/auth/accounts/officer/sessions").header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + officer))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/auth/accounts/officer").header("Authorization", "Bearer " + officer))
                .andExpect(status().isUnauthorized());
        logout(admin);
    }

    @Test
    void newVoterGetsWelcomeEventMustChangePasswordAndCanBePromoted() throws Exception {
        String admin = login("admin", "Admin123!", "WEB");
        mockMvc.perform(post("/v1/auth/accounts")
                        .header("Authorization", "Bearer " + admin)
                        .header("X-Transaction-Id", "it-account-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"1710034065\",\"fullName\":\"Ana Torres\","
                                + "\"email\":\"ana.torres@uce.edu.ec\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("VOTER"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.welcomeStatus").value("QUEUED"));

        Message message = rabbitTemplate.receive(MessagingConfig.WELCOME_QUEUE, 5_000);
        assertThat(message).isNotNull();
        assertThat(message.getMessageProperties().getHeaders().get("X-Transaction-Id")).isEqualTo("it-account-0001");
        String event = new String(message.getBody(), StandardCharsets.UTF_8);
        assertThat(JsonPath.<String>read(event, "$.email")).isEqualTo("ana.torres@uce.edu.ec");
        String temporaryPassword = JsonPath.read(event, "$.temporaryPassword");

        String voter = login("1710034065", temporaryPassword, "MOBILE");
        mockMvc.perform(get("/v1/auth/accounts/admin").header("Authorization", "Bearer " + voter))
                .andExpect(status().isForbidden());
        String changed = mockMvc.perform(post("/v1/auth/password")
                        .header("Authorization", "Bearer " + voter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + temporaryPassword
                                + "\",\"newPassword\":\"MiClave2026\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String newToken = JsonPath.read(changed, "$.accessToken");
        mockMvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + newToken))
                .andExpect(jsonPath("$.mustChangePassword").value(false));

        mockMvc.perform(put("/v1/auth/accounts/1710034065/roles")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"VOTER\",\"POLLING_OFFICER\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(2))
                .andExpect(jsonPath("$.openSessions.length()").value(0));
        mockMvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + newToken))
                .andExpect(status().isUnauthorized());
        logout(admin);
    }

    @Test
    void passwordChangeIsRequiredBeforeOtherEndpoints() throws Exception {
        if (!accounts.existsByUsername("1750000001")) {
            accounts.save(UserAccount.of(UUID.randomUUID(), "1750000001", passwordEncoder.encode("Temp4Password"),
                    Role.VOTER, true).withPassword(passwordEncoder.encode("Temp4Password"), true));
        }
        String token = login("1750000001", "Temp4Password", "WEB");

        mockMvc.perform(get("/v1/auth/accounts/admin").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mockMvc.perform(post("/v1/auth/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Temp4Password\",\"newPassword\":\"corta\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        logout(token);
    }

    @Test
    void nonAdministratorCannotManageAccounts() throws Exception {
        String officer = login("officer", "Officer123!", "WEB");
        mockMvc.perform(post("/v1/auth/accounts")
                        .header("Authorization", "Bearer " + officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"1710034065\",\"fullName\":\"X\",\"email\":\"x@uce.edu.ec\"}"))
                .andExpect(status().isForbidden());
        logout(officer);
    }

    @Test
    void loginWithWrongPasswordReturns401AndRecordsFailure() throws Exception {
        mockMvc.perform(post("/v1/auth/login")
                        .header("X-Transaction-Id", "it-login-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));

        assertThat(transactionLog.findByTransactionId("it-login-0002"))
                .singleElement()
                .satisfies(entry -> assertThat(entry.getOutcome()).isEqualTo("FAILURE"));
    }

    @Test
    void loginWithBlankFieldsReturns400() throws Exception {
        mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.length()").value(2));
    }

    @Test
    void protectedEndpointRequiresToken() throws Exception {
        mockMvc.perform(get("/v1/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/auth/me").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
