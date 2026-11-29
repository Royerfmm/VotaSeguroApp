package com.votaseguro.auth.adapter.out.security;

import com.votaseguro.auth.application.port.out.AuthenticationProviderPort;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.exception.InvalidCredentialsException;
import com.votaseguro.auth.domain.model.Credentials;
import com.votaseguro.auth.domain.model.UserAccount;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Default authentication provider: username and password checked against a BCrypt hash
 * stored in this service's database.
 */
@Component
public class LocalPasswordAuthenticationProvider implements AuthenticationProviderPort {

    private final UserAccountRepositoryPort accounts;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public LocalPasswordAuthenticationProvider(UserAccountRepositoryPort accounts, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        // Used to keep response time similar whether or not the username exists.
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Override
    public UserAccount authenticate(Credentials credentials) {
        Optional<UserAccount> found = accounts.findByUsername(credentials.username());
        String hash = found.map(UserAccount::passwordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(credentials.password(), hash);
        return found
                .filter(account -> passwordMatches && account.active())
                .orElseThrow(InvalidCredentialsException::new);
    }
}
