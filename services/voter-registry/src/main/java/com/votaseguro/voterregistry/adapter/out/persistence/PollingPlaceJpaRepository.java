package com.votaseguro.voterregistry.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface PollingPlaceJpaRepository extends JpaRepository<PollingPlaceEntity, UUID> {

    Optional<PollingPlaceEntity> findByCode(String code);

    boolean existsByCode(String code);

    List<PollingPlaceEntity> findAllByOrderByCodeAsc();
}
