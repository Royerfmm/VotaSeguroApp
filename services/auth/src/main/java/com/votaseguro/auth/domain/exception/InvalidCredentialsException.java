package com.votaseguro.auth.domain.exception;

/**
 * Raised when credentials do not match an active account. The message is intentionally
 * generic so it does not reveal whether the username exists.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid username or password");
    }
}
