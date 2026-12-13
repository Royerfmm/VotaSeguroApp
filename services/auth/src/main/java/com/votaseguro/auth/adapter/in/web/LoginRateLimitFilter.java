package com.votaseguro.auth.adapter.in.web;

import com.votaseguro.auth.adapter.in.web.ProblemResponses.ErrorCode;
import com.votaseguro.auth.config.LoginRateLimitProperties;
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
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Limits login attempts per client address in one-minute windows (protection against password guessing) and
 * answers 429 RATE_LIMITED with Retry-After. The client address comes from the header that Amazon API
 * Gateway overwrites with the caller's address, so a client cannot choose its own address. Counters live in memory, per task.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class LoginRateLimitFilter extends OncePerRequestFilter {

    static final String LOGIN_PATH = "/v1/auth/login";

    private final LoginRateLimitProperties properties;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public LoginRateLimitFilter(LoginRateLimitProperties properties, JsonMapper jsonMapper, Clock clock) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return properties.attemptsPerMinute() == 0
                || !(HttpMethod.POST.matches(request.getMethod()) && LOGIN_PATH.equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long minute = clock.millis() / 60_000;
        Window window = windows.compute(clientAddress(request), (key, current) ->
                current == null || current.minute != minute ? new Window(minute) : current);
        if (window.count.incrementAndGet() > properties.attemptsPerMinute()) {
            response.setHeader("Retry-After", String.valueOf(60 - (clock.millis() / 1000) % 60));
            ProblemDetail problem = ProblemResponses.problem(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.RATE_LIMITED,
                    "Too many requests", "Too many login attempts from this address; wait a minute and try again");
            response.setStatus(problem.getStatus());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            jsonMapper.writeValue(response.getOutputStream(), problem);
            return;
        }
        if (windows.size() > 50_000) {
            windows.entrySet().removeIf(entry -> entry.getValue().minute != minute);
        }
        chain.doFilter(request, response);
    }

    /** The address from the configured client IP header, or the direct peer when there is none. */
    String clientAddress(HttpServletRequest request) {
        String header = properties.clientIpHeader();
        if (!header.isBlank()) {
            String value = request.getHeader(header);
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return request.getRemoteAddr();
    }

    private static final class Window {

        private final long minute;
        private final AtomicInteger count = new AtomicInteger();

        private Window(long minute) {
            this.minute = minute;
        }
    }
}
