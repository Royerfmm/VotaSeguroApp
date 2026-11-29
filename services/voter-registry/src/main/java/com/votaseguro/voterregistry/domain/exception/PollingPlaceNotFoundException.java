package com.votaseguro.voterregistry.domain.exception;

public class PollingPlaceNotFoundException extends RuntimeException {

    public PollingPlaceNotFoundException(String code) {
        super("Polling place not found: %s".formatted(code));
    }
}
