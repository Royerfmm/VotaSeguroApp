package com.votaseguro.voterregistry.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Plays the auth and voting district services in integration tests.
 * Auth answers 201 to account creation, 409 for usernames in {@link #existingAccounts} and 503 for usernames in
 * {@link #failingAccounts}. Voting district knows a few parishes and faculties.
 */
public final class StubServices {

    public static final Set<String> PARISHES = Set.of("170150", "170157", "090150");
    public static final Set<String> FACULTIES = Set.of("FICA", "FCA", "FCM");

    public final Set<String> existingAccounts = ConcurrentHashMap.newKeySet();
    public final Set<String> failingAccounts = ConcurrentHashMap.newKeySet();
    public final List<Call> calls = new CopyOnWriteArrayList<>();
    private final HttpServer server;

    public record Call(String method, String path, String authorization, String transactionId, String body) {
    }

    public StubServices() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        server.createContext("/v1/auth/accounts", this::auth);
        server.createContext("/v1/parishes/", exchange -> catalog(exchange, PARISHES));
        server.createContext("/v1/faculties/", exchange -> catalog(exchange, FACULTIES));
        server.start();
    }

    public String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public void reset() {
        existingAccounts.clear();
        failingAccounts.clear();
        calls.clear();
    }

    public List<Call> callsTo(String method, String pathPrefix) {
        return calls.stream().filter(c -> c.method().equals(method) && c.path().startsWith(pathPrefix)).toList();
    }

    private void auth(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String path = exchange.getRequestURI().getPath();
        calls.add(new Call(exchange.getRequestMethod(), path,
                exchange.getRequestHeaders().getFirst("Authorization"),
                exchange.getRequestHeaders().getFirst("X-Transaction-Id"), body));
        int status = 200;
        if ("POST".equals(exchange.getRequestMethod()) && path.equals("/v1/auth/accounts")) {
            String username = body.replaceAll(".*\"username\"\\s*:\\s*\"(\\d+)\".*", "$1");
            status = failingAccounts.contains(username) ? 503 : existingAccounts.contains(username) ? 409 : 201;
        }
        respond(exchange, status, "{}");
    }

    private void catalog(HttpExchange exchange, Set<String> known) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String code = path.substring(path.lastIndexOf('/') + 1);
        respond(exchange, known.contains(code) ? 200 : 404, "{}");
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    public Map<String, String> properties() {
        return Map.of("votaseguro.services.auth-url", url(), "votaseguro.services.voting-district-url", url());
    }
}
