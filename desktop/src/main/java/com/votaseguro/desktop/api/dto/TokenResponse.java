package com.votaseguro.desktop.api.dto;

import java.time.Instant;

/**
 * A new access token for the same session (after a refresh or a password change).
 */
public record TokenResponse(String accessToken, String tokenType, Instant expiresAt) {
}
