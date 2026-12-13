package com.votaseguro.gateway.config;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Gateway settings, bound from "votaseguro.gateway.*".
 *
 * @param authServiceUrl           base URL of the auth service
 * @param voterRegistryUrl         base URL of the voter registry
 * @param votingDistrictUrl        base URL of the voting district service
 * @param electionUrl              base URL of the election service
 * @param candidateUrl             base URL of the candidate service
 * @param allowedOrigins           browser origins allowed by CORS (the web console)
 * @param sessionCacheTtl          how long a confirmed active session is trusted before asking auth again
 * @param loginAttemptsPerMinute   login requests accepted per client address and minute
 * @param requestsPerMinute        requests accepted per client address and minute on the rest of the API
 */
@ConfigurationProperties(prefix = "votaseguro.gateway")
public record GatewayProperties(URI authServiceUrl, URI voterRegistryUrl, URI votingDistrictUrl,
                                URI electionUrl, URI candidateUrl, List<String> allowedOrigins, Duration sessionCacheTtl, int loginAttemptsPerMinute,
                                int requestsPerMinute) {

    public GatewayProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        sessionCacheTtl = sessionCacheTtl == null ? Duration.ofSeconds(10) : sessionCacheTtl;
        loginAttemptsPerMinute = loginAttemptsPerMinute <= 0 ? 10 : loginAttemptsPerMinute;
        requestsPerMinute = requestsPerMinute <= 0 ? 600 : requestsPerMinute;
    }
}
