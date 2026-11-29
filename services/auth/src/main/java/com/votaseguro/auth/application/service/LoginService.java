package com.votaseguro.auth.application.service;

import com.votaseguro.auth.application.port.in.LoginUseCase;
import com.votaseguro.auth.application.port.out.AuthenticationProviderPort;
import com.votaseguro.auth.application.port.out.SessionRepositoryPort;
import com.votaseguro.auth.application.port.out.TokenIssuerPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.domain.exception.InvalidCredentialsException;
import com.votaseguro.auth.domain.exception.SessionAlreadyActiveException;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.Credentials;
import com.votaseguro.auth.domain.model.SessionEndReason;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.UserSession;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Login use case: verifies credentials, enforces a single active session per account and client type,
 * issues a token bound to the new session and records the outcome in the transaction log.
 */
public class LoginService implements LoginUseCase {

    static final String OPERATION = "LOGIN";

    private final AuthenticationProviderPort authenticationProvider;
    private final SessionRepositoryPort sessions;
    private final TokenIssuerPort tokenIssuer;
    private final TransactionLogPort transactionLog;
    private final SessionPolicy sessionPolicy;
    private final Clock clock;

    public LoginService(AuthenticationProviderPort authenticationProvider, SessionRepositoryPort sessions,
                        TokenIssuerPort tokenIssuer, TransactionLogPort transactionLog,
                        SessionPolicy sessionPolicy, Clock clock) {
        this.authenticationProvider = authenticationProvider;
        this.sessions = sessions;
        this.tokenIssuer = tokenIssuer;
        this.transactionLog = transactionLog;
        this.sessionPolicy = sessionPolicy;
        this.clock = clock;
    }

    @Override
    public LoginResult login(Credentials credentials, ClientType clientType, String deviceLabel,
                             String transactionId) {
        UserAccount account;
        try {
            account = authenticationProvider.authenticate(credentials);
        } catch (InvalidCredentialsException ex) {
            transactionLog.record(transactionId, OPERATION, "FAILURE", credentials.username());
            throw ex;
        }
        Instant now = clock.instant();
        Optional<UserSession> open = sessions.findOpen(account.id(), clientType);
        if (open.isPresent()) {
            if (open.get().isActive(now, sessionPolicy.idleTimeout())) {
                transactionLog.record(transactionId, OPERATION, "SESSION_ACTIVE", account.username());
                throw new SessionAlreadyActiveException();
            }
            sessions.update(open.get().end(SessionEndReason.IDLE, now));
        }
        UserSession session;
        try {
            session = sessions.insert(UserSession.open(account.id(), clientType, deviceLabel, now));
        } catch (SessionAlreadyActiveException ex) {
            transactionLog.record(transactionId, OPERATION, "SESSION_ACTIVE", account.username());
            throw ex;
        }
        AccessToken token = tokenIssuer.issue(account, session.id(), transactionId);
        transactionLog.record(transactionId, OPERATION, "SUCCESS", account.username());
        return new LoginResult(account.id(), account.username(), account.roles(), token.value(), token.expiresAt(),
                session.id(), account.mustChangePassword());
    }
}
