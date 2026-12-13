package com.votaseguro.candidate.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidateJpaRepository extends JpaRepository<CandidateEntity, UUID> {

    List<CandidateEntity> findByListId(UUID listId);

    List<CandidateEntity> findByElectionId(UUID electionId);

    boolean existsByElectionIdAndNationalId(UUID electionId, String nationalId);

    @Modifying
    @Query("delete from CandidateEntity c where c.listId = :listId")
    int deleteByListId(@Param("listId") UUID listId);
}
