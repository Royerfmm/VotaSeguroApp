package com.votaseguro.auth.config;

import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.WelcomeStatus;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the configured accounts if they do not exist yet. Active only when votaseguro.seed.enabled is true:
 * the dev profile seeds its test accounts, and QA and PROD seed only the first administrator, whose password
 * comes from AWS Secrets Manager (QA also seeds the account of the automated tests). An existing account is never
 * changed, and an entry without username or password is skipped, so an environment can leave an optional account
 * empty.
 */
@Component
@ConditionalOnProperty(prefix = "votaseguro.seed", name = "enabled", havingValue = "true")
public class SeedUsersRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedUsersRunner.class);

    private final SeedUsersProperties properties;
    private final UserAccountRepositoryPort accounts;
    private final PasswordEncoder passwordEncoder;

    public SeedUsersRunner(SeedUsersProperties properties, UserAccountRepositoryPort accounts,
                         PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (SeedUsersProperties.SeedUser user : properties.users()) {
            if (isBlank(user.username()) || isBlank(user.password())) {
                continue;
            }
            if (!accounts.existsByUsername(user.username())) {
                accounts.save(new UserAccount(UUID.randomUUID(), user.username(),
                        passwordEncoder.encode(user.password()), user.roles(), true, user.email(), user.fullName(),
                        false, WelcomeStatus.NOT_APPLICABLE));
                log.info("Seeded account '{}' with roles {}", user.username(), user.roles());
            }
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
