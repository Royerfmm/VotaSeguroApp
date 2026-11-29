package com.votaseguro.gateway.config;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings, bound from "votaseguro.jwt.*". The secret is the same one the auth service signs with.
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
