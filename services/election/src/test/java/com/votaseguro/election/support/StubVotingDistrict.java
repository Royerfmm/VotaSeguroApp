package com.votaseguro.election.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Plays the voting district service in integration tests: it knows a few faculties and can be made to fail.
 */
public final class StubVotingDistrict {

    public static final Set<String> FACULTIES = Set.of("FICA", "FCA", "FCM");

    public final AtomicBoolean failing = new AtomicBoolean();
    public final List<String> transactionIds = new CopyOnWriteArrayList<>();
    private final HttpServer server;

    public StubVotingDistrict() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        server.createContext("/v1/faculties/", this::faculty);
        server.start();
    }

    public String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public void reset() {
        failing.set(false);
        transactionIds.clear();
    }

    private void faculty(HttpExchange exchange) throws IOException {
        transactionIds.add(String.valueOf(exchange.getRequestHeaders().getFirst("X-Transaction-Id")));
        String path = exchange.getRequestURI().getPath();
        String code = path.substring(path.lastIndexOf('/') + 1);
        int status = failing.get() ? 503 : FACULTIES.contains(code) ? 200 : 404;
        exchange.sendResponseHeaders(status, -1);
        exchange.close();
    }
}
