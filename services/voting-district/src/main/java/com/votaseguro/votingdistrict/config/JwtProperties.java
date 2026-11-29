package com.votaseguro.votingdistrict.config;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings used to validate tokens issued by the auth service, bound from "votaseguro.jwt.*".
 *
 * @param issuer expected "iss" claim
 * @param secret HMAC key shared with the auth service, at least 32 bytes
 */
@ConfigurationProperties(prefix = "votaseguro.jwt")
public record JwtProperties(String issuer, String secret) {

    private static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "votaseguro.jwt.secret must be set and be at least " + MIN_SECRET_BYTES + " bytes long");
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "votaseguro-auth";
        }
    }
}
