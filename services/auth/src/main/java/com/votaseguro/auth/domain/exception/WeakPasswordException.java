package com.votaseguro.auth.domain.exception;

/**
 * Raised when a new password does not meet {@link com.votaseguro.auth.domain.model.PasswordPolicy}.
 */
public class WeakPasswordException extends RuntimeException {

    public WeakPasswordException() {
        super("The password does not meet the policy: at least 10 characters with uppercase, lowercase and a digit, different from the username");
    }
}
