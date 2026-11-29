package com.votaseguro.auth.application.port.in;

import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.Credentials;
import com.votaseguro.auth.domain.model.Role;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Inbound port: authenticates a user, opens their single session for the client type and returns a token.
 */
public interface LoginUseCase {

    LoginResult login(Credentials credentials, ClientType clientType, String deviceLabel, String transactionId);

    record LoginResult(UUID userId, String username, Set<Role> roles, String accessToken, Instant expiresAt,
                       UUID sessionId, boolean mustChangePassword) {
    }
}
