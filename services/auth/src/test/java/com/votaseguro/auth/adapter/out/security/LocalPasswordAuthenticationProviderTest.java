package com.votaseguro.auth.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.exception.InvalidCredentialsException;
import com.votaseguro.auth.domain.model.Credentials;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.UserAccount;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class LocalPasswordAuthenticationProviderTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Mock
    private UserAccountRepositoryPort accounts;

    private LocalPasswordAuthenticationProvider provider;

    @BeforeEach
    void setUp() {
        provider = new LocalPasswordAuthenticationProvider(accounts, encoder);
    }

    @Test
    void authenticatesActiveAccountWithCorrectPassword() {
        UserAccount account = account(true);
        when(accounts.findByUsername("officer")).thenReturn(Optional.of(account));

        assertThat(provider.authenticate(new Credentials("officer", "Correct123!"))).isEqualTo(account);
    }

    @Test
    void rejectsWrongPassword() {
        when(accounts.findByUsername("officer")).thenReturn(Optional.of(account(true)));

        assertThatThrownBy(() -> provider.authenticate(new Credentials("officer", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void rejectsUnknownUsername() {
        when(accounts.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> provider.authenticate(new Credentials("ghost", "Correct123!")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void rejectsInactiveAccount() {
        when(accounts.findByUsername("officer")).thenReturn(Optional.of(account(false)));

        assertThatThrownBy(() -> provider.authenticate(new Credentials("officer", "Correct123!")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    private UserAccount account(boolean active) {
        return UserAccount.of(UUID.randomUUID(), "officer", encoder.encode("Correct123!"), Role.POLLING_OFFICER, active);
    }
}
