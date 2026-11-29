package com.votaseguro.auth.adapter.out.persistence;

import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.WelcomeStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "user_accounts")
public class UserAccountEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "account_roles", joinColumns = @JoinColumn(name = "account_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private Set<Role> roles = new HashSet<>();

    @Column(nullable = false)
    private boolean active;

    @Column(length = 150)
    private String email;

    @Column(name = "full_name", length = 200)
    private String fullName;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "password_changed_at")
    private Instant passwordChangedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "welcome_status", nullable = false, length = 20)
    private WelcomeStatus welcomeStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserAccountEntity() {
    }

    UserAccountEntity(UUID id, String username, Instant createdAt) {
        this.id = id;
        this.username = username;
        this.createdAt = createdAt;
    }

    void apply(String newPasswordHash, Set<Role> newRoles, boolean newActive, String newEmail, String newFullName,
               boolean newMustChangePassword, WelcomeStatus newWelcomeStatus, Instant now) {
        if (passwordHash != null && !passwordHash.equals(newPasswordHash)) {
            passwordChangedAt = now;
        }
        passwordHash = newPasswordHash;
        roles.clear();
        roles.addAll(newRoles);
        active = newActive;
        email = newEmail;
        fullName = newFullName;
        mustChangePassword = newMustChangePassword;
        welcomeStatus = newWelcomeStatus;
    }

    public UUID getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Set<Role> getRoles() {
        return roles.isEmpty() ? Set.of() : EnumSet.copyOf(roles);
    }

    public boolean isActive() {
        return active;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public WelcomeStatus getWelcomeStatus() {
        return welcomeStatus;
    }
}
