package com.votaseguro.auth.domain.model;

import java.time.Instant;

/**
 * A signed access token issued after a successful authentication.
 */
public record AccessToken(String value, Instant expiresAt) {
}
