package com.votaseguro.auth.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A signed-in session. Its id travels in the "sid" claim of the access token; the token is only accepted
 * while the session is active.
 */
public record UserSession(UUID id, UUID accountId, ClientType clientType, String deviceLabel, Instant createdAt,
                          Instant lastSeenAt, Instant endedAt, SessionEndReason endReason) {

    public UserSession {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(clientType, "clientType");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(lastSeenAt, "lastSeenAt");
    }

    public static UserSession open(UUID accountId, ClientType clientType, String deviceLabel, Instant now) {
        return new UserSession(UUID.randomUUID(), accountId, clientType, deviceLabel, now, now, null, null);
    }

    public boolean isEnded() {
        return endedAt != null;
    }

    /** True when the session has not ended but no heartbeat arrived within the idle timeout. */
    public boolean isIdle(Instant now, Duration idleTimeout) {
        return !isEnded() && lastSeenAt.plus(idleTimeout).isBefore(now);
    }

    public boolean isActive(Instant now, Duration idleTimeout) {
        return !isEnded() && !isIdle(now, idleTimeout);
    }

    public UserSession touch(Instant now) {
        return new UserSession(id, accountId, clientType, deviceLabel, createdAt, now, endedAt, endReason);
    }

    public UserSession end(SessionEndReason reason, Instant now) {
        return new UserSession(id, accountId, clientType, deviceLabel, createdAt, lastSeenAt, now, reason);
    }
}
