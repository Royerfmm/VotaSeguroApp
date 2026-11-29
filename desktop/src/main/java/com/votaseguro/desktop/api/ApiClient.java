package com.votaseguro.desktop.api;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * JSON over HTTP. Every request carries a fresh X-Transaction-Id and, when given, the bearer token.
 */
public class ApiClient {

    public static final String TRANSACTION_HEADER = "X-Transaction-Id";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient httpClient;
    private final ObjectMapper mapper;

    public ApiClient() {
        this(HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
    }

    ApiClient(HttpClient httpClient) {
        this.httpClient = httpClient;
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public <T> T get(URI uri, String token, Class<T> responseType) {
        return send(baseRequest(uri, token).GET().build(), responseType);
    }

    public <T> T post(URI uri, Object body, String token, Class<T> responseType) {
        HttpRequest request = baseRequest(uri, token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(toJson(body)))
                .build();
        return send(request, responseType);
    }

    /**
     * POST without a body, for actions such as heartbeat, refresh or logout.
     *
     * @return the parsed body, or null when the response has none (204)
     */
    public <T> T postWithoutBody(URI uri, String token, Class<T> responseType) {
        return send(baseRequest(uri, token).POST(HttpRequest.BodyPublishers.noBody()).build(), responseType);
    }

    private HttpRequest.Builder baseRequest(URI uri, String token) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(TIMEOUT)
                .header("Accept", "application/json")
                .header(TRANSACTION_HEADER, UUID.randomUUID().toString());
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private <T> T send(HttpRequest request, Class<T> responseType) {
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException ex) {
            throw new ConnectionException("Cannot reach " + request.uri(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ConnectionException("Request interrupted", ex);
        }
        String transactionId = response.headers().firstValue(TRANSACTION_HEADER)
                .orElse(request.headers().firstValue(TRANSACTION_HEADER).orElse(null));
        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            return fromJson(response.body(), responseType);
        }
        throw toApiException(response.statusCode(), response.body(), transactionId);
    }

    private ApiException toApiException(int status, String body, String transactionId) {
        String code = null;
        String detail = null;
        List<String> fields = new ArrayList<>();
        try {
            JsonNode problem = body == null || body.isBlank() ? null : mapper.readTree(body);
            if (problem != null) {
                code = problem.path("code").asText(null);
                detail = problem.path("detail").asText(null);
                problem.path("fields").forEach(field -> fields.add(field.asText()));
            }
        } catch (IOException ignored) {
            // Non-JSON error body (for example from a proxy); the status code is enough.
        }
        return new ApiException(status, code, detail, fields, transactionId);
    }

    private String toJson(Object body) {
        try {
            return mapper.writeValueAsString(body);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Cannot serialize request body", ex);
        }
    }

    private <T> T fromJson(String body, Class<T> type) {
        if (type == Void.class || body == null || body.isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(body, type);
        } catch (IOException ex) {
            throw new IllegalStateException("Unexpected response format", ex);
        }
    }
}
