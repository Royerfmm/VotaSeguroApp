package com.votaseguro.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.votaseguro.auth.application.port.out.TokenIssuerPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.exception.SessionEndedException;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.SessionEndReason;
import com.votaseguro.auth.domain.model.UserSession;
import com.votaseguro.auth.support.InMemorySessionRepository;
import com.votaseguro.auth.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionServiceTest {

    private final InMemorySessionRepository sessions = new InMemorySessionRepository();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T13:00:00Z"));
    private final UserAccountRepositoryPort accounts = mock(UserAccountRepositoryPort.class);
    private final TokenIssuerPort tokenIssuer = mock(TokenIssuerPort.class);
    private final SessionService service = new SessionService(sessions, accounts, tokenIssuer,
            mock(TransactionLogPort.class), new SessionPolicy(Duration.ofMinutes(5)), clock);
    private final UUID accountId = UUID.randomUUID();

    private UserSession open() {
        return sessions.insert(UserSession.open(accountId, ClientType.MOBILE, null, clock.instant()));
    }

    private UserAccount account(boolean active) {
        return UserAccount.of(accountId, "officer", "hash", Role.POLLING_OFFICER, active);
    }

    @Test
    void heartbeatsKeepTheSessionAlive() {
        UserSession session = open();
        for (int minute = 0; minute < 10; minute++) {
            clock.advance(Duration.ofMinutes(1));
            service.heartbeat(session.id());
        }

        assertThat(service.requireActive(session.id()).lastSeenAt()).isEqualTo(clock.instant());
    }

    @Test
    void sessionWithoutHeartbeatEndsAsIdle() {
        UserSession session = open();
        clock.advance(Duration.ofMinutes(6));

        assertThatThrownBy(() -> service.requireActive(session.id())).isInstanceOf(SessionEndedException.class);
        assertThat(sessions.findById(session.id()).orElseThrow().endReason()).isEqualTo(SessionEndReason.IDLE);
    }

    @Test
    void logoutEndsTheSessionImmediately() {
        UserSession session = open();

        service.logout(session.id(), "txn-12345678");

        assertThat(sessions.findById(session.id()).orElseThrow().endReason()).isEqualTo(SessionEndReason.LOGOUT);
        assertThatThrownBy(() -> service.heartbeat(session.id())).isInstanceOf(SessionEndedException.class);
    }

    @Test
    void unknownSessionIsRejected() {
        assertThatThrownBy(() -> service.requireActive(UUID.randomUUID())).isInstanceOf(SessionEndedException.class);
    }

    @Test
    void refreshIssuesANewTokenForTheSameSessionAndCountsAsHeartbeat() {
        UserSession session = open();
        when(accounts.findById(accountId)).thenReturn(Optional.of(account(true)));
        AccessToken renewed = new AccessToken("renewed", clock.instant().plus(Duration.ofMinutes(30)));
        when(tokenIssuer.issue(any(), eq(session.id()), eq("txn-refresh"))).thenReturn(renewed);
        clock.advance(Duration.ofMinutes(4));

        assertThat(service.refresh(accountId, session.id(), "txn-refresh")).isEqualTo(renewed);
        assertThat(sessions.findById(session.id()).orElseThrow().lastSeenAt()).isEqualTo(clock.instant());
    }

    @Test
    void refreshIsRejectedForAnEndedSessionAnotherAccountOrAnInactiveAccount() {
        UserSession session = open();
        when(accounts.findById(accountId)).thenReturn(Optional.of(account(false)));

        assertThatThrownBy(() -> service.refresh(accountId, session.id(), "txn"))
                .isInstanceOf(SessionEndedException.class);
        assertThatThrownBy(() -> service.refresh(UUID.randomUUID(), session.id(), "txn"))
                .isInstanceOf(SessionEndedException.class);
        service.logout(session.id(), "txn");
        assertThatThrownBy(() -> service.refresh(accountId, session.id(), "txn"))
                .isInstanceOf(SessionEndedException.class);
    }
}
