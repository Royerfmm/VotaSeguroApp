package com.votaseguro.voterregistry.adapter.out.http;

import com.votaseguro.voterregistry.application.port.out.AccountServicePort;
import com.votaseguro.voterregistry.domain.exception.ExternalServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Calls the auth service with the administrator's token. Network errors and 5xx answers are retried
 * (Resilience4j "authService": 3 attempts with backoff) behind a circuit breaker; when they keep failing the
 * caller receives {@link ExternalServiceUnavailableException}. Client errors are not retried.
 */
@Component
public class AuthServiceClient implements AccountServicePort {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceClient.class);
    private static final String INSTANCE = "authService";
    private static final String TRANSACTION_HEADER = "X-Transaction-Id";

    private final RestClient restClient;

    public AuthServiceClient(RestClient authRestClient) {
        this.restClient = authRestClient;
    }

    @Override
    @CircuitBreaker(name = INSTANCE)
    @Retry(name = INSTANCE, fallbackMethod = "createUnavailable")
    public CreationResult createVoterAccount(String nationalId, String fullName, String email,
                                             String transactionId) {
        return restClient.post()
                .uri("/v1/auth/accounts")
                .header(HttpHeaders.AUTHORIZATION, BearerTokenRelay.currentBearer())
                .header(TRANSACTION_HEADER, transactionId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", nationalId, "fullName", fullName, "email", email))
                .exchange((request, response) -> {
                    HttpStatusCode status = response.getStatusCode();
                    if (status.is2xxSuccessful()) {
                        return CreationResult.CREATED;
                    }
                    if (status.value() == 409) {
                        return CreationResult.ALREADY_EXISTS;
                    }
                    if (status.is4xxClientError()) {
                        log.warn("Auth refused the account of voter {} with status {}", nationalId, status);
                        return CreationResult.REJECTED;
                    }
                    throw new AuthServerException(status);
                });
    }

    @Override
    @CircuitBreaker(name = INSTANCE)
    @Retry(name = INSTANCE, fallbackMethod = "voidUnavailable")
    public void updateProfile(String nationalId, String fullName, String email, String transactionId) {
        send(restClient.put().uri("/v1/auth/accounts/{username}/profile", nationalId)
                .body(Map.of("fullName", fullName, "email", email)), transactionId);
    }

    @Override
    @CircuitBreaker(name = INSTANCE)
    @Retry(name = INSTANCE, fallbackMethod = "statusUnavailable")
    public void changeStatus(String nationalId, boolean active, String transactionId) {
        send(restClient.patch().uri("/v1/auth/accounts/{username}/status", nationalId)
                .body(Map.of("active", active)), transactionId);
    }

    private void send(RestClient.RequestBodySpec request, String transactionId) {
        request.header(HttpHeaders.AUTHORIZATION, BearerTokenRelay.currentBearer())
                .header(TRANSACTION_HEADER, transactionId)
                .contentType(MediaType.APPLICATION_JSON)
                .exchange((req, response) -> {
                    HttpStatusCode status = response.getStatusCode();
                    if (status.is5xxServerError()) {
                        throw new AuthServerException(status);
                    }
                    if (!status.is2xxSuccessful()) {
                        throw new ExternalServiceUnavailableException("auth",
                                new IllegalStateException("Auth answered " + status));
                    }
                    return null;
                });
    }

    @SuppressWarnings("unused")
    private CreationResult createUnavailable(String nationalId, String fullName, String email, String transactionId,
                                             Throwable cause) {
        throw unavailable(cause);
    }

    @SuppressWarnings("unused")
    private void voidUnavailable(String nationalId, String fullName, String email, String transactionId,
                                 Throwable cause) {
        throw unavailable(cause);
    }

    @SuppressWarnings("unused")
    private void statusUnavailable(String nationalId, boolean active, String transactionId, Throwable cause) {
        throw unavailable(cause);
    }

    private static ExternalServiceUnavailableException unavailable(Throwable cause) {
        return cause instanceof ExternalServiceUnavailableException known
                ? known
                : new ExternalServiceUnavailableException("auth", cause);
    }

    /** A 5xx answer, retried like a network error. */
    static final class AuthServerException extends RuntimeException {

        AuthServerException(HttpStatusCode status) {
            super("Auth answered " + status);
        }
    }
}
