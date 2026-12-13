package com.votaseguro.candidate.application.port.in;

import com.votaseguro.candidate.domain.model.Candidate;
import java.util.List;
import java.util.UUID;

/**
 * Candidates of a list. Only active voters of the roll can run, once per election and at most one per position in
 * each list, and only while the election is a DRAFT. Names come from the voter registry.
 */
public interface ManageCandidatesUseCase {

    Candidate add(UUID listId, String nationalId, UUID positionId, String transactionId, String requestedBy);

    Candidate changePosition(UUID candidateId, UUID positionId, Long expectedVersion, String transactionId,
                             String requestedBy);

    void remove(UUID candidateId, String transactionId, String requestedBy);

    List<Candidate> findByList(UUID listId);
}
