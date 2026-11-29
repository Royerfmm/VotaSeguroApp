package com.votaseguro.desktop.session;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * The signed-in officer. Held only in memory, so closing the app ends the session.
 */
public class Session {

    private final Clock clock;
    private volatile Current current;

    public Session() {
        this(Clock.systemUTC());
    }

    public Session(Clock clock) {
        this.clock = clock;
    }

    public void start(String accessToken, Instant expiresAt, String username, List<String> roles,
                      boolean mustChangePassword) {
        current = new Current(accessToken, expiresAt, username, List.copyOf(roles), mustChangePassword);
    }

    /**
     * Keeps the same officer and session with a new token (after a refresh or a password change).
     */
    public synchronized void replaceToken(String accessToken, Instant expiresAt, boolean mustChangePassword) {
        Current value = current;
        if (value != null) {
            current = new Current(accessToken, expiresAt, value.username(), value.roles(), mustChangePassword);
        }
    }

    public void end() {
        current = null;
    }

    /**
     * @return the active session, or empty if nobody is signed in or the token has expired
     */
    public Optional<Current> current() {
        Current value = current;
        if (value == null || !value.expiresAt().isAfter(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(value);
    }

    /**
     * @return the session even when its token has expired, so the app can still try to sign out
     */
    public Optional<Current> lastKnown() {
        return Optional.ofNullable(current);
    }

    /**
     * @return time left before the token expires, or zero when there is no active session
     */
    public Duration remaining() {
        Current value = current;
        if (value == null) {
            return Duration.ZERO;
        }
        Duration left = Duration.between(clock.instant(), value.expiresAt());
        return left.isNegative() ? Duration.ZERO : left;
    }

    public record Current(String accessToken, Instant expiresAt, String username, List<String> roles,
                          boolean mustChangePassword) {
    }
}
