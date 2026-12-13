package com.votaseguro.candidate.domain.exception;

/**
 * Another service did not answer after the retries, or its circuit breaker is open.
 *
 * @see #service() "election" or "voter-registry"
 */
public class ExternalServiceUnavailableException extends RuntimeException {

    private final String service;

    public ExternalServiceUnavailableException(String service, Throwable cause) {
        super(service + " is not available", cause);
        this.service = service;
    }

    public String service() {
        return service;
    }
}
