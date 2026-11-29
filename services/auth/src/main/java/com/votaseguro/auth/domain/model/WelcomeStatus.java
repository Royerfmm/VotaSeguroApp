package com.votaseguro.auth.domain.model;

/**
 * Delivery state of the welcome message sent when an account is created with a temporary password.
 */
public enum WelcomeStatus {
    /** Accounts created without a welcome message (staff and development accounts). */
    NOT_APPLICABLE,
    /** The event was handed to the message broker; n8n sends the e-mail from there. */
    QUEUED,
    /** The broker could not be reached; an administrator can resend the welcome message. */
    FAILED
}
