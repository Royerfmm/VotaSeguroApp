package com.votaseguro.auth.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.votaseguro.auth.config.JwtProperties;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.WelcomeStatus;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtTokenIssuerTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdefghij";

    @Test
    void issuesSignedTokenWithIdentityRolesSessionAndTransactionId() {
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtProperties properties = new JwtProperties("votaseguro-auth", SECRET, Duration.ofMinutes(30));
        Instant now = Instant.now();
        JwtTokenIssuer issuer = new JwtTokenIssuer(new NimbusJwtEncoder(new ImmutableSecret<>(key)), properties,
                Clock.fixed(now, ZoneOffset.UTC));
        UserAccount account = new UserAccount(UUID.randomUUID(), "voter", "hash", Set.of(Role.VOTER, Role.POLLING_OFFICER),
                true, null, null, true, WelcomeStatus.QUEUED);
        UUID sessionId = UUID.randomUUID();

        AccessToken token = issuer.issue(account, sessionId, "txn-abcdef12");

        Jwt jwt = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build().decode(token.value());
        assertThat(jwt.getSubject()).isEqualTo(account.id().toString());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("votaseguro-auth");
        assertThat(jwt.getClaimAsString("username")).isEqualTo("voter");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("POLLING_OFFICER", "VOTER");
        assertThat(jwt.getClaimAsString("sid")).isEqualTo(sessionId.toString());
        assertThat(jwt.getClaimAsBoolean("pcr")).isTrue();
        assertThat(jwt.getClaimAsString("txn")).isEqualTo("txn-abcdef12");
        assertThat(token.expiresAt()).isEqualTo(now.plus(Duration.ofMinutes(30)));
    }

    @Test
    void rejectsSecretShorterThan32Bytes() {
        assertThatThrownBy(() -> new JwtProperties("votaseguro-auth", "too-short", Duration.ofMinutes(5)))
                .isInstanceOf(IllegalStateException.class);
    }
}
