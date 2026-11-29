package com.votaseguro.gateway.web;

import com.votaseguro.gateway.config.GatewayProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Limits requests per client address in one-minute windows: a small budget for login (protection against
 * password guessing) and a larger one for the rest of the API. Answers 429 RATE_LIMITED with Retry-After.
 * Counters live in memory, which fits one gateway replica; in PROD the AWS API Gateway throttling and
 * Cloudflare rate limiting apply in front of it as well.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    static final String LOGIN_PATH = "/v1/auth/login";

    private final GatewayProperties properties;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(GatewayProperties properties, JsonMapper jsonMapper, Clock clock) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean login = LOGIN_PATH.equals(request.getRequestURI());
        String key = (login ? "login:" : "api:") + request.getRemoteAddr();
        int limit = login ? properties.loginAttemptsPerMinute() : properties.requestsPerMinute();
        long minute = clock.millis() / 60_000;
        Window window = windows.compute(key, (k, current) ->
                current == null || current.minute != minute ? new Window(minute) : current);
        if (window.count.incrementAndGet() > limit) {
            response.setHeader("Retry-After", String.valueOf(60 - (clock.millis() / 1000) % 60));
            Problems.write(response, jsonMapper, Problems.problem(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many requests", "Too many requests from this address; wait a minute and try again"));
            return;
        }
        if (windows.size() > 50_000) {
            windows.entrySet().removeIf(entry -> entry.getValue().minute != minute);
        }
        chain.doFilter(request, response);
    }

    private static final class Window {

        private final long minute;
        private final AtomicInteger count = new AtomicInteger();

        private Window(long minute) {
            this.minute = minute;
        }
    }
}
