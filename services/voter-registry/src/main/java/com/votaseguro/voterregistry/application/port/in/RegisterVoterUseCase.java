package com.votaseguro.voterregistry.application.port.in;

import com.votaseguro.voterregistry.domain.model.Voter;

public interface RegisterVoterUseCase {

    /**
     * Registers a voter and asks the auth service for the login account, which sends the welcome e-mail.
     * The voter is kept even when the account cannot be created; its account status is then FAILED.
     */
    Voter register(RegisterVoterCommand command, String transactionId, String requestedBy);

    /**
     * @param voter            personal data, as text so registration and import share the same validation
     * @param pollingPlaceCode optional; to be assigned automatically
     * @param tableNumber      optional, required when a polling place is given
     */
    record RegisterVoterCommand(VoterFields voter, String pollingPlaceCode, Integer tableNumber) {
    }
}
