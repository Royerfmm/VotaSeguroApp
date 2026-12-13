package com.votaseguro.candidate.adapter.out.http;

import com.votaseguro.candidate.application.port.out.ElectionPort;
import com.votaseguro.candidate.domain.exception.ExternalServiceUnavailableException;
import com.votaseguro.candidate.domain.model.ElectionSnapshot;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Reads an election from the election service with the caller's token, a retry and a circuit breaker
 * (Resilience4j "electionService"). A 404 means the election does not exist.
 */
@Component
public class ElectionClient implements ElectionPort {

    private static final String INSTANCE = "electionService";

    private final RestClient restClient;

    public ElectionClient(RestClient electionRestClient) {
        this.restClient = electionRestClient;
    }

    /** The fields of the election service answer that this service uses. */
    record ElectionBody(UUID id, String code, String name, LocalDate votingDate, String status,
                        List<ElectionSnapshot.Position> positions) {
    }

    @Override
    @CircuitBreaker(name = INSTANCE)
    @Retry(name = INSTANCE, fallbackMethod = "unavailable")
    public Optional<ElectionSnapshot> findElection(UUID electionId) {
        return restClient.get()
                .uri("/v1/elections/{id}", electionId)
                .header(HttpHeaders.AUTHORIZATION, BearerTokenRelay.currentBearer())
                .exchange((request, response) -> {
                    HttpStatusCode status = response.getStatusCode();
                    if (status.value() == 404) {
                        return Optional.<ElectionSnapshot>empty();
                    }
                    if (!status.is2xxSuccessful()) {
                        throw new IllegalStateException("Election service answered " + status);
                    }
                    ElectionBody body = response.bodyTo(ElectionBody.class);
                    return Optional.of(new ElectionSnapshot(body.id(), body.code(), body.name(), body.votingDate(),
                            body.status(), body.positions()));
                });
    }

    @SuppressWarnings("unused")
    private Optional<ElectionSnapshot> unavailable(UUID electionId, Throwable cause) {
        throw new ExternalServiceUnavailableException("election", cause);
    }
}
