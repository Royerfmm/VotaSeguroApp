package com.votaseguro.voterregistry.application.port.in;

import com.votaseguro.voterregistry.domain.model.Voter;

public interface FindVoterUseCase {

    /**
     * Looks up a voter by national id. Every lookup is recorded because it exposes personal data.
     */
    Voter findByNationalId(String nationalId, String transactionId, String requestedBy);
}
