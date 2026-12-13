package com.votaseguro.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Runs the gateway against a stub HTTP server that plays the role of the microservices.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GatewayIntegrationTest {

    private static final String SECRET = "test-secret-for-automated-tests-0123456789";
    private static final Set<String> ENDED_SESSIONS = ConcurrentHashMap.newKeySet();
    private static final Map<String, String> LAST_HEADERS = new ConcurrentHashMap<>();
    private static final HttpServer DOWNSTREAM = startDownstream();
    private static final int CLOSED_PORT = freePort();

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void routes(DynamicPropertyRegistry registry) {
        String downstream = "http://localhost:" + DOWNSTREAM.getAddress().getPort();
        registry.add("votaseguro.gateway.auth-service-url", () -> downstream);
        registry.add("votaseguro.gateway.voter-registry-url", () -> downstream);
        registry.add("votaseguro.gateway.voting-district-url", () -> "http://localhost:" + CLOSED_PORT);
        registry.add("votaseguro.gateway.election-url", () -> "http://localhost:" + CLOSED_PORT);
        registry.add("votaseguro.gateway.candidate-url", () -> "http://localhost:" + CLOSED_PORT);
    }

    @AfterAll
    static void stopDownstream() {
        DOWNSTREAM.stop(0);
    }

    @BeforeEach
    void reset() {
        ENDED_SESSIONS.clear();
        LAST_HEADERS.clear();
    }

    @Test
    @Order(1)
    void loginIsForwardedWithoutTokenAndGetsATransactionId() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(url("/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"admin\",\"password\":\"x\"}")));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("accessToken");
        String transactionId = response.headers().firstValue("X-Transaction-Id").orElseThrow();
        assertThat(LAST_HEADERS.get("x-transaction-id")).isEqualTo(transactionId);
    }

    @Test
    void validTransactionIdFromTheAppIsKept() throws Exception {
        HttpResponse<String> response = send(get("/v1/voters", token(false))
                .header("X-Transaction-Id", "app-generated-1234"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().allValues("X-Transaction-Id")).containsExactly("app-generated-1234");
        assertThat(LAST_HEADERS.get("x-transaction-id")).isEqualTo("app-generated-1234");
        assertThat(LAST_HEADERS.get("authorization")).startsWith("Bearer ");
    }

    @Test
    void requestWithoutTokenIsRejected() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(url("/v1/voters")).GET());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(LAST_HEADERS).isEmpty();
    }

    @Test
    void endedSessionIsRejectedBeforeReachingTheService() throws Exception {
        String sessionId = UUID.randomUUID().toString();
        ENDED_SESSIONS.add(sessionId);

        HttpResponse<String> response = send(get("/v1/voters", token(sessionId, false)));

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).contains("SESSION_ENDED");
        assertThat(LAST_HEADERS).isEmpty();
    }

    @Test
    void temporaryPasswordOnlyReachesAuth() throws Exception {
        HttpResponse<String> blocked = send(get("/v1/voters", token(true)));
        HttpResponse<String> allowed = send(get("/v1/auth/me", token(true)));

        assertThat(blocked.statusCode()).isEqualTo(403);
        assertThat(blocked.body()).contains("PASSWORD_CHANGE_REQUIRED");
        assertThat(allowed.statusCode()).isEqualTo(200);
    }

    @Test
    void unavailableServiceAnswersServiceUnavailable() throws Exception {
        HttpResponse<String> response = send(get("/v1/provinces", token(false)));

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(response.body()).contains("SERVICE_UNAVAILABLE");
    }

    @Test
    void electionAndCandidateRoutesReachTheirServices() throws Exception {
        for (String path : new String[] {"/v1/elections", "/v1/elections/current", "/v1/candidate-lists",
                "/v1/candidates/abc", "/v1/ballots/abc"}) {
            HttpResponse<String> response = send(get(path, token(false)));

            assertThat(response.statusCode()).as(path).isEqualTo(503);
            assertThat(response.body()).as(path).contains("SERVICE_UNAVAILABLE");
        }
    }

    @Test
    void slowRequestsUseTheConfiguredTimeoutInsteadOfTheOneSecondDefault() throws Exception {
        HttpResponse<String> response = send(get("/v1/voters/slow", token(false)));

        assertThat(response.statusCode()).isEqualTo(200);
    }

    @Test
    void corsPreflightAllowsTheWebConsoleOnly() throws Exception {
        HttpResponse<String> allowed = send(HttpRequest.newBuilder(url("/v1/voters"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "PUT"));
        HttpResponse<String> denied = send(HttpRequest.newBuilder(url("/v1/voters"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://evil.example")
                .header("Access-Control-Request-Method", "GET"));

        assertThat(allowed.statusCode()).isEqualTo(200);
        assertThat(allowed.headers().firstValue("Access-Control-Allow-Origin")).contains("http://localhost:5173");
        assertThat(denied.statusCode()).isEqualTo(403);
    }

    @Test
    void actuatorOfTheServicesIsNotRouted() throws Exception {
        HttpResponse<String> response = send(get("/v1/auth/../../actuator/env", token(false)));

        assertThat(response.statusCode()).isIn(400, 401, 403, 404);
    }

    @Test
    @Order(Integer.MAX_VALUE)
    void tooManyLoginAttemptsAreLimited() throws Exception {
        // The limit is 3 per one-minute window. Eight attempts reach it even when the window changes in the middle.
        int last = 0;
        for (int attempt = 0; attempt < 8 && last != 429; attempt++) {
            last = send(HttpRequest.newBuilder(url("/v1/auth/login"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{}"))).statusCode();
        }
        assertThat(last).isEqualTo(429);
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder get(String path, String token) {
        return HttpRequest.newBuilder(url(path)).header("Authorization", "Bearer " + token).GET();
    }

    private URI url(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String token(boolean passwordChangeRequired) throws Exception {
        return token(UUID.randomUUID().toString(), passwordChangeRequired);
    }

    private static String token(String sessionId, boolean passwordChangeRequired) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("votaseguro-auth")
                .subject(UUID.randomUUID().toString())
                .claim("username", "admin")
                .claim("roles", List.of("ADMINISTRATOR"))
                .claim("sid", sessionId)
                .claim("pcr", passwordChangeRequired)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(600)))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }

    private static HttpServer startDownstream() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/v1/auth/sessions/current", exchange -> {
                String sid = sessionOf(exchange);
                exchange.sendResponseHeaders(sid != null && ENDED_SESSIONS.contains(sid) ? 401 : 200, -1);
                exchange.close();
            });
            server.createContext("/v1/voters/slow", exchange -> {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            server.createContext("/", exchange -> {
                exchange.getRequestHeaders().forEach((name, values) ->
                        LAST_HEADERS.put(name.toLowerCase(), values.getFirst()));
                byte[] body = "{\"accessToken\":\"stub\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.getResponseHeaders().add("X-Transaction-Id",
                        exchange.getRequestHeaders().getFirst("X-Transaction-Id"));
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String sessionOf(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null) {
            return null;
        }
        try {
            return SignedJWT.parse(header.substring("Bearer ".length())).getJWTClaimsSet().getStringClaim("sid");
        } catch (Exception exception) {
            return null;
        }
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
