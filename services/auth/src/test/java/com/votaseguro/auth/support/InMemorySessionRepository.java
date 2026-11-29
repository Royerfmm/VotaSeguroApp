package com.votaseguro.auth.support;

import com.votaseguro.auth.application.port.out.SessionRepositoryPort;
import com.votaseguro.auth.domain.exception.SessionAlreadyActiveException;
import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.UserSession;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Test double that enforces the same rule as the database index: one open session per account and client type.
 */
public class InMemorySessionRepository implements SessionRepositoryPort {

    private final Map<UUID, UserSession> sessions = new LinkedHashMap<>();

    @Override
    public Optional<UserSession> findById(UUID id) {
        return Optional.ofNullable(sessions.get(id));
    }

    @Override
    public Optional<UserSession> findOpen(UUID accountId, ClientType clientType) {
        return sessions.values().stream()
                .filter(s -> s.accountId().equals(accountId) && s.clientType() == clientType && !s.isEnded())
                .findFirst();
    }

    @Override
    public List<UserSession> findOpenByAccount(UUID accountId) {
        return sessions.values().stream().filter(s -> s.accountId().equals(accountId) && !s.isEnded()).toList();
    }

    @Override
    public UserSession insert(UserSession session) {
        if (findOpen(session.accountId(), session.clientType()).isPresent()) {
            throw new SessionAlreadyActiveException();
        }
        sessions.put(session.id(), session);
        return session;
    }

    @Override
    public UserSession update(UserSession session) {
        sessions.put(session.id(), session);
        return session;
    }

    public List<UserSession> all() {
        return List.copyOf(sessions.values());
    }
}
