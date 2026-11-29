package com.votaseguro.votingdistrict.integration;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Runs the catalog API against a real MySQL with the Flyway migrations (requires Docker).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class VotingDistrictApiIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4.13");

    @Autowired
    private MockMvc mockMvc;
    @Value("${votaseguro.jwt.secret}")
    private String secret;

    @Test
    void listsTheTwentyFourProvinces() throws Exception {
        mockMvc.perform(get("/v1/provinces").header("Authorization", bearer("VOTER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(24)))
                .andExpect(header().string("Cache-Control", containsString("max-age=3600")));
    }

    @Test
    void browsesProvinceCantonAndParish() throws Exception {
        mockMvc.perform(get("/v1/provinces/17/cantons").header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == '1701')].name").value("Quito"));
        mockMvc.perform(get("/v1/cantons/1701/parishes").header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("URBAN"));
        mockMvc.perform(get("/v1/parishes/170157").header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cumbayá"))
                .andExpect(jsonPath("$.canton.name").value("Quito"))
                .andExpect(jsonPath("$.province.name").value("Pichincha"));
    }

    @Test
    void browsesFacultyBuildingAndRoom() throws Exception {
        mockMvc.perform(get("/v1/faculties").header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)));
        mockMvc.perform(get("/v1/faculties/FICA/buildings").header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/v1/buildings/FICA-EA/rooms").header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].capacity").isNumber());
    }

    @Test
    void unknownCodeReturnsStableErrorCode() throws Exception {
        mockMvc.perform(get("/v1/parishes/999999").header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATALOG_ENTRY_NOT_FOUND"))
                .andExpect(jsonPath("$.entryType").value("PARISH"));
    }

    @Test
    void catalogRequiresTokenAndIsReadOnly() throws Exception {
        mockMvc.perform(get("/v1/provinces")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/v1/provinces").header("Authorization", bearer("ADMINISTRATOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void transactionIdIsReturned() throws Exception {
        mockMvc.perform(get("/v1/faculties").header("Authorization", bearer("VOTER"))
                        .header("X-Transaction-Id", "test-txn-12345"))
                .andExpect(header().string("X-Transaction-Id", "test-txn-12345"));
    }

    private String bearer(String role) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("votaseguro-auth")
                .subject(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(5, ChronoUnit.MINUTES))
                .claim("username", "tester")
                .claim("roles", List.of(role))
                .build();
        String token = new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return "Bearer " + token;
    }
}
