package com.votaseguro.desktop.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import com.votaseguro.desktop.api.dto.LoginResponse;
import com.votaseguro.desktop.api.dto.VoterResponse;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Exercises the HTTP client against a local in-process server.
 */
class ApiClientTest {

    private HttpServer server;
    private URI baseUrl;
    private final Map<String, String> lastHeaders = new ConcurrentHashMap<>();
    private volatile String lastBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/auth/login", exchange -> {
            capture(exchange);
            respond(exchange, 200, """
                    {"accessToken":"jwt","tokenType":"Bearer","expiresAt":"2099-01-01T00:00:00Z",
                     "userId":"u1","username":"officer","roles":["VOTER","POLLING_OFFICER"],
                     "sessionId":"s1","mustChangePassword":true}""");
        });
        server.createContext("/v1/auth/sessions/current/heartbeat", exchange -> {
            capture(exchange);
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.createContext("/v1/voters/by-national-id/0912345675", exchange -> {
            capture(exchange);
            respond(exchange, 200, """
                    {"id":"v1","nationalId":"0912345675","firstName":"Carlos","lastName":"Benitez",
                     "birthDate":"1988-07-02","email":"c@example.com","tableNumber":4,"active":false,
                     "pollingPlace":{"code":"PP-GYE-001","name":"School","address":"Street 1",
                                     "canton":"Guayaquil","province":"Guayas"}}""");
        });
        server.createContext("/v1/voters/by-national-id/1750000000", exchange -> {
            exchange.getResponseHeaders().add("X-Transaction-Id", "server-txn-1");
            respond(exchange, 404, """
                    {"title":"Voter not found","status":404,"detail":"Voter not found","code":"VOTER_NOT_FOUND"}""");
        });
        server.createContext("/broken", exchange -> respond(exchange, 502, "<html>Bad gateway</html>"));
        server.start();
        baseUrl = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void postsJsonWithTransactionIdAndParsesResponse() {
        AuthApi api = new AuthApi(new ApiClient(), baseUrl);

        LoginResponse response = api.login("officer", "Officer123!", "MESA-01");

        assertThat(response.roles()).containsExactly("VOTER", "POLLING_OFFICER");
        assertThat(response.mustChangePassword()).isTrue();
        assertThat(response.expiresAt()).isNotNull();
        assertThat(lastHeaders.get("x-transaction-id")).hasSize(36);
        assertThat(lastHeaders.get("content-type")).isEqualTo("application/json");
        assertThat(lastHeaders).doesNotContainKey("authorization");
        assertThat(lastBody).contains("\"username\":\"officer\"", "\"clientType\":\"DESKTOP\"",
                "\"deviceLabel\":\"MESA-01\"");
    }

    @Test
    void acceptsEmptyResponsesWithTheBearerToken() {
        AuthApi api = new AuthApi(new ApiClient(), baseUrl);

        api.heartbeat("jwt-token");

        assertThat(lastHeaders.get("authorization")).isEqualTo("Bearer jwt-token");
    }

    @Test
    void sendsBearerTokenAndIgnoresUnknownFields() {
        VoterRegistryApi api = new VoterRegistryApi(new ApiClient(), baseUrl);

        VoterResponse voter = api.findByNationalId("0912345675", "jwt-token");

        assertThat(lastHeaders.get("authorization")).isEqualTo("Bearer jwt-token");
        assertThat(voter.lastName()).isEqualTo("Benitez");
        assertThat(voter.birthDate()).hasYear(1988);
        assertThat(voter.active()).isFalse();
    }

    @Test
    void turnsProblemResponsesIntoApiException() {
        VoterRegistryApi api = new VoterRegistryApi(new ApiClient(), baseUrl);

        assertThatThrownBy(() -> api.findByNationalId("1750000000", "jwt"))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.status()).isEqualTo(404);
                    assertThat(ex.code()).isEqualTo("VOTER_NOT_FOUND");
                    assertThat(ex.transactionId()).isEqualTo("server-txn-1");
                });
    }

    @Test
    void handlesNonJsonErrorBodies() {
        ApiClient client = new ApiClient();

        assertThatThrownBy(() -> client.get(baseUrl.resolve("/broken"), null, String.class))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.status()).isEqualTo(502);
                    assertThat(ex.code()).isNull();
                });
    }

    @Test
    void reportsUnreachableServiceAsConnectionException() {
        server.stop(0);
        AuthApi api = new AuthApi(new ApiClient(), baseUrl);

        assertThatThrownBy(() -> api.login("officer", "x", "MESA-01")).isInstanceOf(ConnectionException.class);
    }

    private void capture(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        lastHeaders.clear();
        exchange.getRequestHeaders().forEach((name, values) -> lastHeaders.put(name.toLowerCase(), values.get(0)));
        lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
