package com.votaseguro.auth.domain.model;

/**
 * Roles recognized by the platform. The value is embedded in the JWT "role" claim.
 */
public enum Role {
    VOTER,
    POLLING_OFFICER,
    ANALYST,
    ADMINISTRATOR,
    AUDITOR
}
