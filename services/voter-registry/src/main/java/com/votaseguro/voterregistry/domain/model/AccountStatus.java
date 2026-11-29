package com.votaseguro.voterregistry.domain.model;

/**
 * State of the voter's login account in the auth service.
 */
public enum AccountStatus {
    /** Registered; the account has not been requested yet or is being created. */
    PENDING,
    /** The account exists and the welcome e-mail was queued. */
    CREATED,
    /** The auth service could not create it; an administrator can retry. */
    FAILED
}
