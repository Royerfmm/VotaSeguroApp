package com.votaseguro.auth.adapter.in.web.dto;

import java.time.Instant;
import java.util.UUID;

public record SessionStatusResponse(UUID sessionId, String clientType, boolean active, Instant lastSeenAt) {
}
