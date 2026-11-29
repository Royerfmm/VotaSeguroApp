package com.votaseguro.auth.adapter.in.web.dto;

import java.time.Instant;
import java.util.List;

public record CurrentUserResponse(String userId, String username, List<String> roles, String sessionId,
                                  boolean mustChangePassword, Instant expiresAt) {
}
