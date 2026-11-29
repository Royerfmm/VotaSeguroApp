package com.votaseguro.auth.domain.exception;

/**
 * Raised when signing in while the account already has an active session for the same client type.
 */
public class SessionAlreadyActiveException extends RuntimeException {

    public SessionAlreadyActiveException() {
        super("The account already has an active session on another device");
    }
}
