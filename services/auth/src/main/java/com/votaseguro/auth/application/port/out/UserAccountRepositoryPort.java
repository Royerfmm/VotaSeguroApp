package com.votaseguro.auth.application.port.out;

import com.votaseguro.auth.domain.model.UserAccount;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound port for reading and storing user accounts.
 */
public interface UserAccountRepositoryPort {

    Optional<UserAccount> findByUsername(String username);

    Optional<UserAccount> findById(UUID id);

    boolean existsByUsername(String username);

    UserAccount save(UserAccount account);
}
