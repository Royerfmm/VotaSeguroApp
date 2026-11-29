package com.votaseguro.auth.application.service;

import java.time.Duration;
import java.util.Objects;

/**
 * Session rules shared by the use cases.
 *
 * @param idleTimeout time without a heartbeat after which a session ends by itself
 */
public record SessionPolicy(Duration idleTimeout) {

    public SessionPolicy {
        Objects.requireNonNull(idleTimeout, "idleTimeout");
    }
}
