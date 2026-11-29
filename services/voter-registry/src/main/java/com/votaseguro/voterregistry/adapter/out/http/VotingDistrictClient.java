package com.votaseguro.voterregistry.adapter.out.http;

import com.votaseguro.voterregistry.application.port.out.DistrictCatalogPort;
import com.votaseguro.voterregistry.domain.exception.ExternalServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Checks parish and faculty codes against the voting district service, with the caller's token, a retry and a
 * circuit breaker (Resilience4j "votingDistrict").
 */
@Component
public class VotingDistrictClient implements DistrictCatalogPort {

    private static final String INSTANCE = "votingDistrict";

    private final RestClient restClient;

    public VotingDistrictClient(RestClient votingDistrictRestClient) {
        this.restClient = votingDistrictRestClient;
    }

    @Override
    @CircuitBreaker(name = INSTANCE)
    @Retry(name = INSTANCE, fallbackMethod = "unavailable")
    public boolean parishExists(String parishCode) {
        return exists("/v1/parishes/{code}", parishCode);
    }

    @Override
    @CircuitBreaker(name = INSTANCE)
    @Retry(name = INSTANCE, fallbackMethod = "unavailable")
    public boolean facultyExists(String facultyCode) {
        return exists("/v1/faculties/{code}", facultyCode);
    }

    private boolean exists(String path, String code) {
        return restClient.get()
                .uri(path, code)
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
