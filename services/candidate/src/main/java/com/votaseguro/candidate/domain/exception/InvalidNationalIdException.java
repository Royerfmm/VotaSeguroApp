package com.votaseguro.candidate.domain.exception;

public class InvalidNationalIdException extends RuntimeException {

    public InvalidNationalIdException(String value) {
        super("Invalid national id: %s".formatted(value));
    }
}
