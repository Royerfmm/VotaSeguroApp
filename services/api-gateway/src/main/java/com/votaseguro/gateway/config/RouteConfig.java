package com.votaseguro.gateway.config;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.filter.CircuitBreakerFilterFunctions.circuitBreaker;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

import java.net.URI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Routes of the public API. Each microservice has its own circuit breaker: when it fails repeatedly the
 * gateway answers 503 SERVICE_UNAVAILABLE at once instead of making every app wait for a timeout.
 * Actuator endpoints of the services are never routed.
 */
@Configuration
public class RouteConfig {

    static final URI FALLBACK = URI.create("forward:/fallback/unavailable");

    @Bean
    RouterFunction<ServerResponse> authRoutes(GatewayProperties properties) {
        return route("auth-service")
                .route(path("/v1/auth/**"), http())
                .before(uri(properties.authServiceUrl()))
                .filter(circuitBreaker("authService", FALLBACK))
                .build();
    }

    @Bean
    RouterFunction<ServerResponse> voterRegistryRoutes(GatewayProperties properties) {
        return route("voter-registry")
                .route(path("/v1/voters", "/v1/voters/**", "/v1/polling-places", "/v1/polling-places/**"), http())
                .before(uri(properties.voterRegistryUrl()))
                .filter(circuitBreaker("voterRegistry", FALLBACK))
                .build();
    }

    @Bean
    RouterFunction<ServerResponse> votingDistrictRoutes(GatewayProperties properties) {
        return route("voting-district")
                .route(path("/v1/provinces", "/v1/provinces/**", "/v1/cantons/**", "/v1/parishes/**", "/v1/faculties",
                        "/v1/faculties/**", "/v1/buildings/**"), http())
                .before(uri(properties.votingDistrictUrl()))
                .filter(circuitBreaker("votingDistrict", FALLBACK))
                .build();
    }

    @Bean
    RouterFunction<ServerResponse> electionRoutes(GatewayProperties properties) {
        return route("election")
                .route(path("/v1/elections", "/v1/elections/**"), http())
                .before(uri(properties.electionUrl()))
                .filter(circuitBreaker("electionService", FALLBACK))
                .build();
    }

    @Bean
    RouterFunction<ServerResponse> candidateRoutes(GatewayProperties properties) {
        return route("candidate")
                .route(path("/v1/candidate-lists", "/v1/candidate-lists/**", "/v1/candidates/**",
                        "/v1/ballots/**"), http())
                .before(uri(properties.candidateUrl()))
                .filter(circuitBreaker("candidateService", FALLBACK))
                .build();
    }
}
