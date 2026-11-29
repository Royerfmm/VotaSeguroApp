package com.votaseguro.voterregistry.config;

import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * HTTP clients for the auth and voting district services, with short timeouts so a slow service fails fast and
 * the retry and circuit breaker can act. The builder from Spring Boot adds tracing, so the calls appear in the
 * same trace as the incoming request.
 */
@Configuration
public class HttpClientsConfig {

    @Bean
    RestClient authRestClient(RestClient.Builder builder, ServiceEndpointsProperties endpoints) {
        return client(builder, endpoints, endpoints.authUrl().toString());
    }

    @Bean
    RestClient votingDistrictRestClient(RestClient.Builder builder, ServiceEndpointsProperties endpoints) {
        return client(builder, endpoints, endpoints.votingDistrictUrl().toString());
    }

    private static RestClient client(RestClient.Builder builder, ServiceEndpointsProperties endpoints,
                                     String baseUrl) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(endpoints.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(endpoints.readTimeout());
        return builder.clone().baseUrl(baseUrl).requestFactory(requestFactory).build();
    }
}
