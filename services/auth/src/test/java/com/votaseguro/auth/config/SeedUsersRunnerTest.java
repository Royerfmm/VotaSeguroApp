package com.votaseguro.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.UserAccount;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class SeedUsersRunnerTest {

    @Mock
    private UserAccountRepositoryPort accounts;

    @Test
    @SuppressWarnings("deprecation")
    void createsMissingAccountsAndSkipsEntriesWithoutUsernameOrPassword() {
        SeedUsersProperties properties = new SeedUsersProperties(true, List.of(
                new SeedUsersProperties.SeedUser("admin", "Secret12345", Set.of(Role.ADMINISTRATOR), "Admin", null),
                new SeedUsersProperties.SeedUser("", "", Set.of(Role.ADMINISTRATOR), "QA Automation", null),
                new SeedUsersProperties.SeedUser("qa-automation", null, Set.of(Role.ADMINISTRATOR), null, null)));
        when(accounts.existsByUsername("admin")).thenReturn(false);

        new SeedUsersRunner(properties, accounts, NoOpPasswordEncoder.getInstance())
                .run(new DefaultApplicationArguments());

        ArgumentCaptor<UserAccount> saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(accounts).save(saved.capture());
        assertThat(saved.getValue().username()).isEqualTo("admin");
        verify(accounts, never()).existsByUsername("");
        verify(accounts, never()).existsByUsername("qa-automation");
    }

    @Test
    @SuppressWarnings("deprecation")
    void neverChangesAnExistingAccount() {
        SeedUsersProperties properties = new SeedUsersProperties(true, List.of(
                new SeedUsersProperties.SeedUser("admin", "Secret12345", Set.of(Role.ADMINISTRATOR), "Admin", null)));
        when(accounts.existsByUsername("admin")).thenReturn(true);

        new SeedUsersRunner(properties, accounts, NoOpPasswordEncoder.getInstance())
                .run(new DefaultApplicationArguments());

        verify(accounts, never()).save(any());
    }
}
