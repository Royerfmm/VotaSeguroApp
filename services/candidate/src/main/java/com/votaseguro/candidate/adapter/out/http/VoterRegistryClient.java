package com.votaseguro.candidate.adapter.out.http;

import com.votaseguro.candidate.application.port.out.VoterRegistryPort;
import com.votaseguro.candidate.domain.exception.ExternalServiceUnavailableException;
import com.votaseguro.candidate.domain.model.RegisteredVoter;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Looks a person up in the voter registry with the administrator's token, a retry and a circuit breaker
 * (Resilience4j "voterRegistry"). A 404 means the person is not on the roll.
 */
@Component
public class VoterRegistryClient implements VoterRegistryPort {

    private static final String INSTANCE = "voterRegistry";

    private final RestClient restClient;

    public VoterRegistryClient(RestClient voterRegistryRestClient) {
        this.restClient = voterRegistryRestClient;
    }

    /** The fields of the voter registry answer that this service uses. */
    record VoterBody(String nationalId, String firstName, String lastName, boolean active) {
    }

    @Override
    @CircuitBreaker(name = INSTANCE)
    @Retry(name = INSTANCE, fallbackMethod = "unavailable")
    public Optional<RegisteredVoter> findVoter(String nationalId) {
        return restClient.get()
                .uri("/v1/voters/by-national-id/{id}", nationalId)
                .header(HttpHeaders.AUTHORIZATION, BearerTokenRelay.currentBearer())
                .exchange((request, response) -> {
                    HttpStatusCode status = response.getStatusCode();
                    if (status.value() == 404) {
                        return Optional.<RegisteredVoter>empty();
                    }
                    if (!status.is2xxSuccessful()) {
                        throw new IllegalStateException("Voter registry answered " + status);
                    }
                    VoterBody body = response.bodyTo(VoterBody.class);
                    return Optional.of(new RegisteredVoter(body.nationalId(), body.firstName(), body.lastName(),
                            body.active()));
                });
    }

    @SuppressWarnings("unused")
    private Optional<RegisteredVoter> unavailable(String nationalId, Throwable cause) {
        throw new ExternalServiceUnavailableException("voter-registry", cause);
    }
}
