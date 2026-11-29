package com.votaseguro.voterregistry.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface VoterImportJpaRepository extends JpaRepository<VoterImportEntity, UUID> {
}
