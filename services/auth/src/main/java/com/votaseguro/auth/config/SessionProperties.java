package com.votaseguro.auth.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Session settings, bound from "votaseguro.session.*".
 *
 * @param idleTimeout time without a heartbeat after which a session ends (apps send one every minute)
 */
@ConfigurationProperties(prefix = "votaseguro.session")
public record SessionProperties(Duration idleTimeout) {

    public SessionProperties {
        if (idleTimeout == null) {
            idleTimeout = Duration.ofMinutes(5);
        }
    }
}
