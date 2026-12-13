package com.votaseguro.candidate.application.port.out;

import com.votaseguro.candidate.domain.model.Candidate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CandidateRepositoryPort {

    Candidate save(Candidate candidate);

    Optional<Candidate> findCandidate(UUID id);

    List<Candidate> findByList(UUID listId);

    List<Candidate> findCandidatesByElection(UUID electionId);

    boolean existsInElection(UUID electionId, String nationalId);

    void deleteCandidate(UUID id);

    void deleteByList(UUID listId);
}
