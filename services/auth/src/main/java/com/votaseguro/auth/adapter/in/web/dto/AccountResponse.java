package com.votaseguro.auth.adapter.in.web.dto;

import com.votaseguro.auth.application.port.in.AdministerAccountsUseCase.AccountDetails;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.UserSession;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Account summary for the web console. Never includes the password hash.
 */
public record AccountResponse(UUID id, String username, String fullName, String email, List<String> roles,
                              boolean active, boolean mustChangePassword, String welcomeStatus,
                              List<OpenSession> openSessions) {

    public static AccountResponse from(UserAccount account, List<UserSession> sessions) {
        return new AccountResponse(account.id(), account.username(), account.fullName(), account.email(),
                account.roles().stream().map(Enum::name).sorted().toList(), account.active(),
                account.mustChangePassword(), account.welcomeStatus().name(),
                sessions.stream().map(OpenSession::from).toList());
    }

    public static AccountResponse from(AccountDetails details) {
        return from(details.account(), details.openSessions());
    }

    public record OpenSession(UUID id, String clientType, String deviceLabel, Instant createdAt,
                              Instant lastSeenAt) {

        static OpenSession from(UserSession session) {
            return new OpenSession(session.id(), session.clientType().name(), session.deviceLabel(),
                    session.createdAt(), session.lastSeenAt());
        }
    }
}
