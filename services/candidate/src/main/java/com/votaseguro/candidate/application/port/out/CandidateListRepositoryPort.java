package com.votaseguro.candidate.application.port.out;

import com.votaseguro.candidate.domain.model.CandidateList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CandidateListRepositoryPort {

    CandidateList save(CandidateList list);

    Optional<CandidateList> findById(UUID id);

    List<CandidateList> findByElection(UUID electionId);

    void delete(UUID id);
}
