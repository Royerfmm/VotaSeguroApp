package com.votaseguro.candidate.adapter.in.web.dto;

import com.votaseguro.candidate.domain.model.Candidate;
import java.util.UUID;

public record CandidateResponse(UUID id, UUID listId, UUID electionId, UUID positionId, String positionName,
                                String nationalId, String firstNames, String lastNames, String fullName,
                                Long version) {

    public static CandidateResponse from(Candidate candidate) {
        return new CandidateResponse(candidate.id(), candidate.listId(), candidate.electionId(),
                candidate.positionId(), candidate.positionName(), candidate.nationalId(), candidate.firstNames(),
                candidate.lastNames(), candidate.fullName(), candidate.version());
    }
}
