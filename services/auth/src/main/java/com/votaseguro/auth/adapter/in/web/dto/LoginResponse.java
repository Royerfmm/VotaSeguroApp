package com.votaseguro.auth.adapter.in.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LoginResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        UUID userId,
        String username,
        List<String> roles,
        UUID sessionId,
        boolean mustChangePassword) {
}
