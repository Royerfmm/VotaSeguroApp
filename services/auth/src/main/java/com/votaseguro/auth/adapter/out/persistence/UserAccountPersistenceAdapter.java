package com.votaseguro.auth.adapter.out.persistence;

import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.model.UserAccount;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistence adapter that maps between the domain model and JPA entities.
 */
@Component
class UserAccountPersistenceAdapter implements UserAccountRepositoryPort {

    private final UserAccountJpaRepository repository;
    private final Clock clock;

    UserAccountPersistenceAdapter(UserAccountJpaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public Optional<UserAccount> findByUsername(String username) {
        return repository.findByUsername(username).map(UserAccountPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<UserAccount> findById(UUID id) {
        return repository.findById(id).map(UserAccountPersistenceAdapter::toDomain);
    }

    @Override
    public boolean existsByUsername(String username) {
        return repository.existsByUsername(username);
    }

    @Override
    @Transactional
    public UserAccount save(UserAccount account) {
        UserAccountEntity entity = repository.findById(account.id())
                .orElseGet(() -> new UserAccountEntity(account.id(), account.username(), clock.instant()));
        entity.apply(account.passwordHash(), account.roles(), account.active(), account.email(), account.fullName(),
                account.mustChangePassword(), account.welcomeStatus(), clock.instant());
        return toDomain(repository.save(entity));
    }

    private static UserAccount toDomain(UserAccountEntity entity) {
        return new UserAccount(entity.getId(), entity.getUsername(), entity.getPasswordHash(), entity.getRoles(),
                entity.isActive(), entity.getEmail(), entity.getFullName(), entity.isMustChangePassword(),
                entity.getWelcomeStatus());
    }
}
