package com.votaseguro.auth.domain.exception;

/**
 * Raised when an administration operation targets an account that does not exist.
 */
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException() {
        super("No account exists with that username");
    }
}
