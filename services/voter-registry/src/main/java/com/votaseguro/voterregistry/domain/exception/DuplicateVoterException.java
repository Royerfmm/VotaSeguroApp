package com.votaseguro.voterregistry.domain.exception;

public class DuplicateVoterException extends RuntimeException {

    public DuplicateVoterException(String nationalId) {
        super("A voter with national id %s already exists".formatted(nationalId));
    }
}
