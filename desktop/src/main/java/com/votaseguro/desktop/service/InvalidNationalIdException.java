package com.votaseguro.desktop.service;

public class InvalidNationalIdException extends RuntimeException {

    public InvalidNationalIdException(String value) {
        super("Invalid national id: " + value);
    }
}
