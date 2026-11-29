package com.votaseguro.auth.config;

import com.votaseguro.auth.domain.model.Role;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Accounts created at startup by {@link SeedUsersRunner} when {@code enabled} is true.
 */
@ConfigurationProperties(prefix = "votaseguro.seed")
public record SeedUsersProperties(boolean enabled, List<SeedUser> users) {

    public SeedUsersProperties {
        users = users == null ? List.of() : List.copyOf(users);
    }

    public record SeedUser(String username, String password, Set<Role> roles, String fullName, String email) {
    }
}
