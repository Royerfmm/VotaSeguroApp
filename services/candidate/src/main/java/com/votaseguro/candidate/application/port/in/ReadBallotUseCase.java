package com.votaseguro.candidate.application.port.in;

import com.votaseguro.candidate.domain.model.Ballot;
import java.util.UUID;

public interface ReadBallotUseCase {

    /**
     * @param preview true for staff (administrator, analyst, auditor), who may see the ballot of a DRAFT election
     */
    Ballot ballot(UUID electionId, boolean preview);
}
