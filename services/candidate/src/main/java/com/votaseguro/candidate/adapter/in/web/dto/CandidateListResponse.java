package com.votaseguro.candidate.adapter.in.web.dto;

import com.votaseguro.candidate.domain.model.Candidate;
import com.votaseguro.candidate.domain.model.CandidateList;
import java.util.List;
import java.util.UUID;

/**
 * A list with its candidates (one per authority at most).
 */
public record CandidateListResponse(UUID id, UUID electionId, String name, String acronym, int ballotNumber,
                                    String color, List<CandidateResponse> candidates, Long version) {

    public static CandidateListResponse from(CandidateList list, List<Candidate> candidates) {
        return new CandidateListResponse(list.id(), list.electionId(), list.name(), list.acronym(),
                list.ballotNumber(), list.color(), candidates.stream().map(CandidateResponse::from).toList(),
                list.version());
    }
}
