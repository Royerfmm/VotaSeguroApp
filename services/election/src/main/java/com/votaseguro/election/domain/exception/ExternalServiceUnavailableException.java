package com.votaseguro.election.domain.exception;

/**
 * Another service did not answer after the retries, or its circuit breaker is open.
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
