package com.votaseguro.candidate.application.port.in;

import com.votaseguro.candidate.domain.model.CandidateList;
import java.util.List;
import java.util.UUID;

/**
 * Lists (parties or movements) of an election. Changes are allowed only while the election is a DRAFT.
 */
public interface ManageCandidateListsUseCase {

    record ListFields(String name, String acronym, int ballotNumber, String color) {
    }

    CandidateList create(UUID electionId, ListFields fields, String transactionId, String requestedBy);

    CandidateList update(UUID listId, ListFields fields, Long expectedVersion, String transactionId,
                         String requestedBy);

    void delete(UUID listId, String transactionId, String requestedBy);

    List<CandidateList> findByElection(UUID electionId);

    CandidateList get(UUID listId);
}
