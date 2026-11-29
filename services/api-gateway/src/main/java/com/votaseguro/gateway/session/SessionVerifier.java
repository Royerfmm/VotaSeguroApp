package com.votaseguro.gateway.session;

import com.votaseguro.gateway.config.GatewayProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Asks the auth service whether the session of a token is still active (GET /v1/auth/sessions/current).
 * A positive answer is cached for a few seconds so that busy screens do not call auth on every request.
 * The call runs inside a circuit breaker; when auth cannot answer, access is denied (fail closed).
 */
@Component
public class SessionVerifier {

    private final RestClient restClient;
    private final CircuitBreaker circuitBreaker;
    private final GatewayProperties properties;
    private final Clock clock;
    private final Map<String, Instant> confirmedUntil = new ConcurrentHashMap<>();

    public SessionVerifier(RestClient.Builder builder, CircuitBreakerFactory<?, ?> circuitBreakers,
                           GatewayProperties properties, Clock clock) {
        this.restClient = builder.baseUrl(properties.authServiceUrl().toString()).build();
        this.circuitBreaker = circuitBreakers.create("sessionCheck");
        this.properties = properties;
        this.clock = clock;
    }

    public SessionStatus verify(String sessionId, String bearerToken) {
        Instant now = clock.instant();
        Instant until = confirmedUntil.get(sessionId);
        if (until != null && until.isAfter(now)) {
            return SessionStatus.ACTIVE;
        }
        SessionStatus status = circuitBreaker.run(() -> ask(bearerToken), failure -> SessionStatus.UNKNOWN);
        if (status == SessionStatus.ACTIVE) {
            confirmedUntil.put(sessionId, now.plus(properties.sessionCacheTtl()));
            if (confirmedUntil.size() > 100_000) {
                confirmedUntil.values().removeIf(instant -> instant.isBefore(now));
            }
        } else {
            confirmedUntil.remove(sessionId);
        }
        return status;
    }

    /** Forgets a session immediately, used when the user signs out through the gateway. */
    public void forget(String sessionId) {
        confirmedUntil.remove(sessionId);
    }

    private SessionStatus ask(String bearerToken) {
        return restClient.get()
                .uri("/v1/auth/sessions/current")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                .exchange((request, response) -> {
                    HttpStatusCode code = response.getStatusCode();
                    if (code.is2xxSuccessful()) {
                        return SessionStatus.ACTIVE;
                    }
                    if (code.value() == 401) {
                        return SessionStatus.ENDED;
                    }
                    throw new IllegalStateException("Unexpected status from auth: " + code);
                });
    }

    public enum SessionStatus {
        ACTIVE,
        ENDED,
        /** The auth service did not answer; the request is refused with 503. */
        UNKNOWN
    }
}
