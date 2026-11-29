package com.votaseguro.auth.domain.exception;

/**
 * Raised when creating an account whose username is already taken.
 */
public class DuplicateAccountException extends RuntimeException {

    public DuplicateAccountException() {
        super("An account with that username already exists");
    }
}
