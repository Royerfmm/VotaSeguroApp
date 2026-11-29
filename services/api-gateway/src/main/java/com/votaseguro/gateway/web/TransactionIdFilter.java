package com.votaseguro.gateway.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Creates the X-Transaction-Id of every request at the entry point of the platform, as the architecture
 * defines. A valid id sent by the app is kept; otherwise a new UUID is generated. The id is forwarded to the
 * microservice, returned to the app and added to the logging context.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TransactionIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Transaction-Id";
    public static final String ATTRIBUTE = "votaseguro.transactionId";
    static final String MDC_KEY = "transactionId";

    private static final Pattern VALID_ID = Pattern.compile("^[A-Za-z0-9-]{8,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String transactionId = incoming != null && VALID_ID.matcher(incoming).matches()
                ? incoming
                : UUID.randomUUID().toString();
        request.setAttribute(ATTRIBUTE, transactionId);
        response.setHeader(HEADER, transactionId);
        MDC.put(MDC_KEY, transactionId);
        try {
            chain.doFilter(new TransactionIdRequest(request, transactionId), new TransactionIdResponse(response));
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    /**
     * Exposes the final transaction id as a request header, so the proxied request carries it.
     */
    static final class TransactionIdRequest extends HttpServletRequestWrapper {

        private final String transactionId;

        TransactionIdRequest(HttpServletRequest request, String transactionId) {
            super(request);
            this.transactionId = transactionId;
        }

        @Override
        public String getHeader(String name) {
            return HEADER.equalsIgnoreCase(name) ? transactionId : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return HEADER.equalsIgnoreCase(name)
                    ? Collections.enumeration(Set.of(transactionId))
                    : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new LinkedHashSet<>(Collections.list(super.getHeaderNames()));
            names.removeIf(HEADER::equalsIgnoreCase);
            names.add(HEADER);
            return Collections.enumeration(names);
        }
    }

    /**
     * Keeps a single X-Transaction-Id on the response: the copy returned by the microservice is dropped,
     * because the gateway already set the same value.
     */
    static final class TransactionIdResponse extends HttpServletResponseWrapper {

        TransactionIdResponse(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void addHeader(String name, String value) {
            if (!HEADER.equalsIgnoreCase(name)) {
                super.addHeader(name, value);
            }
        }

        @Override
        public void setHeader(String name, String value) {
            if (!HEADER.equalsIgnoreCase(name)) {
                super.setHeader(name, value);
            }
        }
    }
}
