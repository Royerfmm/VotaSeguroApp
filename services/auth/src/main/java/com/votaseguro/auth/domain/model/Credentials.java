package com.votaseguro.auth.domain.model;

/**
 * Credentials presented by a client. Additional factors (for example an MFA code)
 * can be added here without changing the login use case contract.
 */
public record Credentials(String username, String password) {

    @Override
    public String toString() {
        return "Credentials[username=" + username + ", password=***]";
    }
}
