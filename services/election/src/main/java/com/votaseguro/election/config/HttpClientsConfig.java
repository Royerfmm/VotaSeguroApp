package com.votaseguro.election.config;

import com.votaseguro.election.adapter.in.web.TransactionIdFilter;
import java.net.http.HttpClient;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * HTTP client for the voting district service, with short timeouts so a slow service fails fast and the retry
 * and circuit breaker can act. The builder from Spring Boot adds tracing, so the calls appear in the same trace
 * as the incoming request, and every call carries the X-Transaction-Id of the request that made it.
 */
@Configuration
public class HttpClientsConfig {

    @Bean
    RestClient votingDistrictRestClient(RestClient.Builder builder, ServiceEndpointsProperties endpoints) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(endpoints.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(endpoints.readTimeout());
        return builder.clone().baseUrl(endpoints.votingDistrictUrl().toString()).requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    String transactionId = MDC.get(TransactionIdFilter.MDC_KEY);
                    if (transactionId != null) {
                        request.getHeaders().set(TransactionIdFilter.HEADER, transactionId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }
}
