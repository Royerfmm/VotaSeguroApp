package com.votaseguro.candidate.config;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Other services this one calls, bound from "votaseguro.services.*". The calls go directly inside the cluster
 * network, not through the API gateway.
 */
@ConfigurationProperties(prefix = "votaseguro.services")
public record ServiceEndpointsProperties(URI electionUrl, URI voterRegistryUrl, Duration connectTimeout,
                                         Duration readTimeout) {

    public ServiceEndpointsProperties {
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(2) : connectTimeout;
        readTimeout = readTimeout == null ? Duration.ofSeconds(3) : readTimeout;
    }
}
