package com.votaseguro.auth.config;

import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.WelcomeStatus;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the configured test accounts if they do not exist yet. Active only in the "dev" profile,
 * so no default credentials ever reach QA or PROD.
 */
@Component
@Profile("dev")
public class DevUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevUserSeeder.class);

    private final SeedUsersProperties properties;
    private final UserAccountRepositoryPort accounts;
    private final PasswordEncoder passwordEncoder;

    public DevUserSeeder(SeedUsersProperties properties, UserAccountRepositoryPort accounts,
                         PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (SeedUsersProperties.SeedUser user : properties.users()) {
            if (!accounts.existsByUsername(user.username())) {
                accounts.save(new UserAccount(UUID.randomUUID(), user.username(),
                        passwordEncoder.encode(user.password()), user.roles(), true, user.email(), user.fullName(),
                        false, WelcomeStatus.NOT_APPLICABLE));
                log.info("Seeded development account '{}' with roles {}", user.username(), user.roles());
            }
        }
    }
}
