package com.votaseguro.desktop.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * @param roles              every role of the account (a polling officer also keeps VOTER)
 * @param mustChangePassword true while the account still has the temporary password of the welcome e-mail
 */
public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, String userId,
                            String username, List<String> roles, String sessionId, boolean mustChangePassword) {

    public LoginResponse {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }
}
