package com.votaseguro.candidate.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Plays the election service and the voter registry in integration tests. Elections and voters are added by the
 * tests; the voter registry can be made to fail.
 */
public final class StubServices {

    public static final UUID RECTOR = UUID.fromString("11111111-1111-1111-1111-111111111111");
    public static final UUID DEAN = UUID.fromString("22222222-2222-2222-2222-222222222222");

    public final Map<UUID, String> electionStatus = new ConcurrentHashMap<>();
    public final Map<String, Boolean> voters = new ConcurrentHashMap<>();
    public final AtomicBoolean registryFailing = new AtomicBoolean();
    public final List<String> transactionIds = new CopyOnWriteArrayList<>();
    private final HttpServer server;

    public StubServices() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        server.createContext("/v1/elections/", this::election);
        server.createContext("/v1/voters/by-national-id/", this::voter);
        server.start();
    }

    public String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public void reset() {
        registryFailing.set(false);
        transactionIds.clear();
    }

    private void election(HttpExchange exchange) throws IOException {
        transactionIds.add(String.valueOf(exchange.getRequestHeaders().getFirst("X-Transaction-Id")));
        String path = exchange.getRequestURI().getPath();
        UUID id = UUID.fromString(path.substring(path.lastIndexOf('/') + 1));
        String status = electionStatus.get(id);
        if (status == null) {
            respond(exchange, 404, "{}");
            return;
        }
        respond(exchange, 200, """
                {"id":"%s","code":"FEUE-2027","name":"Student council","votingDate":"2027-01-20","status":"%s",
                 "positions":[{"id":"%s","name":"Rector","displayOrder":1},
                              {"id":"%s","name":"Dean","displayOrder":2}],"editable":true}
                """.formatted(id, status, RECTOR, DEAN));
    }

    private void voter(HttpExchange exchange) throws IOException {
        transactionIds.add(String.valueOf(exchange.getRequestHeaders().getFirst("X-Transaction-Id")));
        if (registryFailing.get()) {
            respond(exchange, 503, "{}");
            return;
        }
        String path = exchange.getRequestURI().getPath();
        String nationalId = path.substring(path.lastIndexOf('/') + 1);
        Boolean active = voters.get(nationalId);
        if (active == null) {
            respond(exchange, 404, "{\"code\":\"VOTER_NOT_FOUND\"}");
            return;
        }
        respond(exchange, 200, """
                {"nationalId":"%s","firstName":"Ana Lucia","lastName":"Paredes Mora","active":%s,"email":"a@b.ec"}
                """.formatted(nationalId, active));
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
