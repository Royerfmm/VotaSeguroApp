package com.votaseguro.auth.domain.exception;

/**
 * Raised when an administrator tries to assign roles outside the voter and polling officer roles.
 */
public class InvalidRoleAssignmentException extends RuntimeException {

    public InvalidRoleAssignmentException() {
        super("Only VOTER and POLLING_OFFICER can be assigned here, and VOTER is always kept");
    }
}
