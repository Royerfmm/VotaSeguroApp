package com.votaseguro.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.votaseguro.auth.application.port.in.LoginUseCase.LoginResult;
import com.votaseguro.auth.application.port.out.AuthenticationProviderPort;
import com.votaseguro.auth.application.port.out.TokenIssuerPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.domain.exception.InvalidCredentialsException;
import com.votaseguro.auth.domain.exception.SessionAlreadyActiveException;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.Credentials;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.SessionEndReason;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.support.InMemorySessionRepository;
import com.votaseguro.auth.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    private static final String TXN = "txn-12345678";
    private static final Duration IDLE = Duration.ofMinutes(5);

    @Mock
    private AuthenticationProviderPort authenticationProvider;
    @Mock
    private TokenIssuerPort tokenIssuer;
    @Mock
    private TransactionLogPort transactionLog;

    private final InMemorySessionRepository sessions = new InMemorySessionRepository();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T13:00:00Z"));
    private final Credentials credentials = new Credentials("officer", "secret");
    private final UserAccount officer = UserAccount.of(UUID.randomUUID(), "officer", "hash", Role.POLLING_OFFICER,
            true);
    private LoginService service;

    @BeforeEach
    void setUp() {
        service = new LoginService(authenticationProvider, sessions, tokenIssuer, transactionLog,
                new SessionPolicy(IDLE), clock);
    }

    @Test
    void opensSessionReturnsTokenAndRecordsSuccess() {
        Instant expiresAt = Instant.parse("2026-12-01T13:30:00Z");
        when(authenticationProvider.authenticate(credentials)).thenReturn(officer);
        when(tokenIssuer.issue(eq(officer), any(), eq(TXN))).thenReturn(new AccessToken("signed-token", expiresAt));

        LoginResult result = service.login(credentials, ClientType.DESKTOP, "PC 3", TXN);

        assertThat(result.accessToken()).isEqualTo("signed-token");
        assertThat(result.roles()).containsExactly(Role.POLLING_OFFICER);
        assertThat(result.sessionId()).isEqualTo(sessions.all().getFirst().id());
        assertThat(sessions.all().getFirst().deviceLabel()).isEqualTo("PC 3");
        verify(transactionLog).record(TXN, LoginService.OPERATION, "SUCCESS", "officer");
    }

    @Test
    void rejectsSecondLoginFromAnotherComputerWhileTheFirstSessionIsActive() {
        when(authenticationProvider.authenticate(credentials)).thenReturn(officer);
        when(tokenIssuer.issue(eq(officer), any(), eq(TXN))).thenReturn(new AccessToken("t", Instant.now()));
        service.login(credentials, ClientType.DESKTOP, "PC 1", TXN);
        clock.advance(Duration.ofMinutes(2));

        assertThatThrownBy(() -> service.login(credentials, ClientType.DESKTOP, "PC 2", TXN))
                .isInstanceOf(SessionAlreadyActiveException.class);

        assertThat(sessions.all()).hasSize(1);
        verify(transactionLog).record(TXN, LoginService.OPERATION, "SESSION_ACTIVE", "officer");
    }

    @Test
    void replacesASessionThatWentIdle() {
        when(authenticationProvider.authenticate(credentials)).thenReturn(officer);
        when(tokenIssuer.issue(eq(officer), any(), eq(TXN))).thenReturn(new AccessToken("t", Instant.now()));
        service.login(credentials, ClientType.DESKTOP, "PC 1", TXN);
        clock.advance(IDLE.plusSeconds(1));

        service.login(credentials, ClientType.DESKTOP, "PC 2", TXN);

        assertThat(sessions.all()).hasSize(2);
        assertThat(sessions.all().getFirst().endReason()).isEqualTo(SessionEndReason.IDLE);
        assertThat(sessions.all().getLast().isEnded()).isFalse();
    }

    @Test
    void allowsTheSameAccountOnADifferentApp() {
        when(authenticationProvider.authenticate(credentials)).thenReturn(officer);
        when(tokenIssuer.issue(eq(officer), any(), eq(TXN))).thenReturn(new AccessToken("t", Instant.now()));

        service.login(credentials, ClientType.DESKTOP, null, TXN);
        service.login(credentials, ClientType.MOBILE, null, TXN);

        assertThat(sessions.findOpenByAccount(officer.id())).hasSize(2);
    }

    @Test
    void recordsFailureAndRethrowsWhenCredentialsAreInvalid() {
        when(authenticationProvider.authenticate(credentials)).thenThrow(new InvalidCredentialsException());

        assertThatThrownBy(() -> service.login(credentials, ClientType.WEB, null, TXN))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(transactionLog).record(TXN, LoginService.OPERATION, "FAILURE", "officer");
        verify(tokenIssuer, never()).issue(any(), any(), any());
        assertThat(sessions.all()).isEmpty();
    }
}
