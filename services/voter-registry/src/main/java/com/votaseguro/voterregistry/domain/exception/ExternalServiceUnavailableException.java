package com.votaseguro.voterregistry.domain.exception;

/**
 * A service this one depends on (auth or voting district) did not answer, even after the retries.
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
