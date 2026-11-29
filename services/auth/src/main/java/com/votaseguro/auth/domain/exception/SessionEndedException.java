package com.votaseguro.auth.domain.exception;

/**
 * Raised when a token belongs to a session that was closed (logout, idle timeout or administrator).
 */
public class SessionEndedException extends RuntimeException {

    public SessionEndedException() {
        super("The session has ended; sign in again");
    }
}
