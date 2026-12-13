package com.votaseguro.candidate.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidateListJpaRepository extends JpaRepository<CandidateListEntity, UUID> {

    List<CandidateListEntity> findByElectionId(UUID electionId);
}
