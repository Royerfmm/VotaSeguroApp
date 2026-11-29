package com.votaseguro.auth.domain.exception;

/**
 * Raised when the current password given to change it does not match.
 */
public class InvalidCurrentPasswordException extends RuntimeException {

    public InvalidCurrentPasswordException() {
        super("The current password is not correct");
    }
}
