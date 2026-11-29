package com.votaseguro.auth.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings, bound from "votaseguro.jwt.*".
 *
 * @param issuer         value of the "iss" claim
 * @param secret         HMAC signing key, at least 32 bytes; supplied through an environment variable
 * @param accessTokenTtl lifetime of an access token
 */
@ConfigurationProperties(prefix = "votaseguro.jwt")
public record JwtProperties(String issuer, String secret, Duration accessTokenTtl) {

    private static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "votaseguro.jwt.secret must be set and be at least " + MIN_SECRET_BYTES + " bytes long");
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "votaseguro-auth";
        }
        if (accessTokenTtl == null) {
            accessTokenTtl = Duration.ofMinutes(30);
        }
    }
}
