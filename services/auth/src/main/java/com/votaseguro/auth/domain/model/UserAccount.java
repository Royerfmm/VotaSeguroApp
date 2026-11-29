package com.votaseguro.auth.domain.model;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * A platform account that can authenticate. Framework-free domain object.
 *
 * @param roles              every role granted to the account; a polling officer keeps VOTER so they can vote too
 * @param mustChangePassword true while the account still uses a temporary password
 * @param welcomeStatus      delivery state of the welcome message that carries the temporary password
 */
public record UserAccount(UUID id, String username, String passwordHash, Set<Role> roles, boolean active,
                          String email, String fullName, boolean mustChangePassword,
                          WelcomeStatus welcomeStatus) {

    public UserAccount {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(passwordHash, "passwordHash");
        if (roles == null || roles.isEmpty()) {
            throw new IllegalArgumentException("An account needs at least one role");
        }
        roles = Set.copyOf(EnumSet.copyOf(roles));
        welcomeStatus = welcomeStatus == null ? WelcomeStatus.NOT_APPLICABLE : welcomeStatus;
    }

    /** Account with a single role and no profile data, used by tests and the dev seeder. */
    public static UserAccount of(UUID id, String username, String passwordHash, Role role, boolean active) {
        return new UserAccount(id, username, passwordHash, Set.of(role), active, null, null, false,
                WelcomeStatus.NOT_APPLICABLE);
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }

    public UserAccount withRoles(Set<Role> newRoles) {
        return new UserAccount(id, username, passwordHash, newRoles, active, email, fullName, mustChangePassword,
                welcomeStatus);
    }

    public UserAccount withActive(boolean newActive) {
        return new UserAccount(id, username, passwordHash, roles, newActive, email, fullName, mustChangePassword,
                welcomeStatus);
    }

    public UserAccount withPassword(String newPasswordHash, boolean temporary) {
        return new UserAccount(id, username, newPasswordHash, roles, active, email, fullName, temporary,
                welcomeStatus);
    }

    public UserAccount withWelcomeStatus(WelcomeStatus status) {
        return new UserAccount(id, username, passwordHash, roles, active, email, fullName, mustChangePassword,
                status);
    }

    public UserAccount withProfile(String newEmail, String newFullName) {
        return new UserAccount(id, username, passwordHash, roles, active, newEmail, newFullName, mustChangePassword,
                welcomeStatus);
    }
}
