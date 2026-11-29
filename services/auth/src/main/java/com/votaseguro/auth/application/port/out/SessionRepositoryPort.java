package com.votaseguro.auth.application.port.out;

import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.UserSession;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound port for sessions. The store guarantees at most one open session per account and client type;
 * {@link #insert} throws {@link com.votaseguro.auth.domain.exception.SessionAlreadyActiveException} when a
 * concurrent login already opened one.
 */
public interface SessionRepositoryPort {

    Optional<UserSession> findById(UUID id);

    Optional<UserSession> findOpen(UUID accountId, ClientType clientType);

    List<UserSession> findOpenByAccount(UUID accountId);

    UserSession insert(UserSession session);

    UserSession update(UserSession session);
}
