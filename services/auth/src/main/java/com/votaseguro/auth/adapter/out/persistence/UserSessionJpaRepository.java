package com.votaseguro.auth.adapter.out.persistence;

import com.votaseguro.auth.domain.model.ClientType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface UserSessionJpaRepository extends JpaRepository<UserSessionEntity, UUID> {

    Optional<UserSessionEntity> findByAccountIdAndClientTypeAndEndedAtIsNull(UUID accountId, ClientType clientType);

    List<UserSessionEntity> findByAccountIdAndEndedAtIsNull(UUID accountId);
}
