package com.votaseguro.auth.application.service;

import com.votaseguro.auth.application.port.in.ManageSessionUseCase;
import com.votaseguro.auth.application.port.out.SessionRepositoryPort;
import com.votaseguro.auth.application.port.out.TokenIssuerPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.exception.SessionEndedException;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.SessionEndReason;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.UserSession;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Keeps sessions alive with heartbeats, renews their tokens, closes them on logout and ends idle ones lazily when
 * they are checked.
 */
public class SessionService implements ManageSessionUseCase {

    private final SessionRepositoryPort sessions;
    private final UserAccountRepositoryPort accounts;
    private final TokenIssuerPort tokenIssuer;
    private final TransactionLogPort transactionLog;
    private final SessionPolicy sessionPolicy;
    private final Clock clock;

    public SessionService(SessionRepositoryPort sessions, UserAccountRepositoryPort accounts, TokenIssuerPort tokenIssuer,
                          TransactionLogPort transactionLog, SessionPolicy sessionPolicy, Clock clock) {
        this.sessions = sessions;
        this.accounts = accounts;
        this.tokenIssuer = tokenIssuer;
        this.transactionLog = transactionLog;
        this.sessionPolicy = sessionPolicy;
        this.clock = clock;
    }

    @Override
    public UserSession requireActive(UUID sessionId) {
        UserSession session = sessions.findById(sessionId).orElseThrow(SessionEndedException::new);
        Instant now = clock.instant();
        if (session.isIdle(now, sessionPolicy.idleTimeout())) {
            sessions.update(session.end(SessionEndReason.IDLE, now));
            throw new SessionEndedException();
        }
        if (session.isEnded()) {
            throw new SessionEndedException();
        }
        return session;
    }

    @Override
    public void heartbeat(UUID sessionId) {
        UserSession session = requireActive(sessionId);
        sessions.update(session.touch(clock.instant()));
    }

    @Override
    public AccessToken refresh(UUID accountId, UUID sessionId, String transactionId) {
        UserSession session = requireActive(sessionId);
        if (!session.accountId().equals(accountId)) {
            throw new SessionEndedException();
        }
        UserAccount account = accounts.findById(accountId)
                .filter(UserAccount::active)
                .orElseThrow(SessionEndedException::new);
        sessions.update(session.touch(clock.instant()));
        return tokenIssuer.issue(account, session.id(), transactionId);
    }

    @Override
    public void logout(UUID sessionId, String transactionId) {
        sessions.findById(sessionId)
                .filter(session -> !session.isEnded())
                .ifPresent(session -> {
                    sessions.update(session.end(SessionEndReason.LOGOUT, clock.instant()));
                    transactionLog.record(transactionId, "LOGOUT", "SUCCESS", session.accountId().toString());
                });
    }
}
