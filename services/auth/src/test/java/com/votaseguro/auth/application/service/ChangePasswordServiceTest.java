package com.votaseguro.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.votaseguro.auth.application.port.out.PasswordHasherPort;
import com.votaseguro.auth.application.port.out.TokenIssuerPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.exception.InvalidCurrentPasswordException;
import com.votaseguro.auth.domain.exception.WeakPasswordException;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.WelcomeStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChangePasswordServiceTest {

    private final UserAccountRepositoryPort accounts = mock(UserAccountRepositoryPort.class);
    private final TokenIssuerPort tokenIssuer = mock(TokenIssuerPort.class);
    private final PasswordHasherPort hasher = new PasswordHasherPort() {
        @Override
        public String hash(String rawPassword) {
            return "hashed:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String hash) {
            return hash.equals("hashed:" + rawPassword);
        }
    };
    private final ChangePasswordService service = new ChangePasswordService(accounts, hasher, tokenIssuer,
            mock(TransactionLogPort.class));
    private final UUID sessionId = UUID.randomUUID();
    private UserAccount account;

    @BeforeEach
    void setUp() {
        account = new UserAccount(UUID.randomUUID(), "1712345675", "hashed:Temp4Password", Set.of(Role.VOTER), true,
                "ana@uce.edu.ec", "Ana Torres", true, WelcomeStatus.QUEUED);
        when(accounts.findById(account.id())).thenReturn(Optional.of(account));
        when(accounts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void replacesTemporaryPasswordAndIssuesTokenForTheSameSession() {
        when(tokenIssuer.issue(any(), eq(sessionId), eq("txn-1"))).thenReturn(new AccessToken("new", Instant.now()));

        AccessToken token = service.changePassword(account.id(), sessionId, "Temp4Password", "MiClave2026", "txn-1");

        assertThat(token.value()).isEqualTo("new");
        ArgumentCaptor<UserAccount> saved = ArgumentCaptor.forClass(UserAccount.class);
        org.mockito.Mockito.verify(accounts).save(saved.capture());
        assertThat(saved.getValue().mustChangePassword()).isFalse();
        assertThat(saved.getValue().passwordHash()).isEqualTo("hashed:MiClave2026");
    }

    @Test
    void rejectsWrongCurrentPassword() {
        assertThatThrownBy(() -> service.changePassword(account.id(), sessionId, "wrong", "MiClave2026", "txn-1"))
                .isInstanceOf(InvalidCurrentPasswordException.class);
    }

    @Test
    void rejectsWeakOrRepeatedPassword() {
        assertThatThrownBy(() -> service.changePassword(account.id(), sessionId, "Temp4Password", "corta", "txn-1"))
                .isInstanceOf(WeakPasswordException.class);
        assertThatThrownBy(() -> service.changePassword(account.id(), sessionId, "Temp4Password", "Temp4Password",
                "txn-1")).isInstanceOf(WeakPasswordException.class);
    }
}
