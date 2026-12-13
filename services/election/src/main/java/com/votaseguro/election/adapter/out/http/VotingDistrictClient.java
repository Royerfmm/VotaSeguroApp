package com.votaseguro.election.adapter.out.http;

import com.votaseguro.election.application.port.out.FacultyCatalogPort;
import com.votaseguro.election.domain.exception.ExternalServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Checks faculty codes against the voting district service, with the caller's token, a retry and a circuit
 * breaker (Resilience4j "votingDistrict").
 */
@Component
public class VotingDistrictClient implements FacultyCatalogPort {

    private static final String INSTANCE = "votingDistrict";

    private final RestClient restClient;

    public VotingDistrictClient(RestClient votingDistrictRestClient) {
        this.restClient = votingDistrictRestClient;
    }

    @Override
    @CircuitBreaker(name = INSTANCE)
    @Retry(name = INSTANCE, fallbackMethod = "unavailable")
    public boolean facultyExists(String facultyCode) {
        return restClient.get()
                .uri("/v1/faculties/{code}", facultyCode)
                .header(HttpHeaders.AUTHORIZATION, BearerTokenRelay.currentBearer())
                .exchange((request, response) -> {
                    HttpStatusCode status = response.getStatusCode();
                    if (status.is2xxSuccessful()) {
                        return true;
                    }
                    if (status.value() == 404) {
                        return false;
                    }
                    throw new IllegalStateException("Voting district answered " + status);
                });
    }

    @SuppressWarnings("unused")
    private boolean unavailable(String code, Throwable cause) {
        throw new ExternalServiceUnavailableException("voting-district", cause);
    }
}
