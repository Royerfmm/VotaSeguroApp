package com.votaseguro.auth.adapter.out.persistence;

import com.votaseguro.auth.application.port.out.SessionRepositoryPort;
import com.votaseguro.auth.domain.exception.SessionAlreadyActiveException;
import com.votaseguro.auth.domain.exception.SessionEndedException;
import com.votaseguro.auth.domain.model.ClientType;
import com.votaseguro.auth.domain.model.UserSession;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Stores sessions in PostgreSQL. The partial unique index uq_user_sessions_open (one row with ended_at IS NULL
 * per account and client type) makes two simultaneous logins impossible: the second insert fails here.
 */
@Component
class SessionPersistenceAdapter implements SessionRepositoryPort {

    private final UserSessionJpaRepository repository;

    SessionPersistenceAdapter(UserSessionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<UserSession> findById(UUID id) {
        return repository.findById(id).map(SessionPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<UserSession> findOpen(UUID accountId, ClientType clientType) {
        return repository.findByAccountIdAndClientTypeAndEndedAtIsNull(accountId, clientType)
                .map(SessionPersistenceAdapter::toDomain);
    }

    @Override
    public List<UserSession> findOpenByAccount(UUID accountId) {
        return repository.findByAccountIdAndEndedAtIsNull(accountId).stream()
                .map(SessionPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public UserSession insert(UserSession session) {
        try {
            return toDomain(repository.saveAndFlush(new UserSessionEntity(session.id(), session.accountId(),
                    session.clientType(), session.deviceLabel(), session.createdAt(), session.lastSeenAt(),
                    session.endedAt(), session.endReason())));
        } catch (DataIntegrityViolationException ex) {
            throw new SessionAlreadyActiveException();
        }
    }

    @Override
    public UserSession update(UserSession session) {
        UserSessionEntity entity = repository.findById(session.id()).orElseThrow(SessionEndedException::new);
        entity.update(session.lastSeenAt(), session.endedAt(), session.endReason());
        return toDomain(repository.saveAndFlush(entity));
    }

    private static UserSession toDomain(UserSessionEntity entity) {
        return new UserSession(entity.getId(), entity.getAccountId(), entity.getClientType(),
                entity.getDeviceLabel(), entity.getCreatedAt(), entity.getLastSeenAt(), entity.getEndedAt(),
                entity.getEndReason());
    }
}
