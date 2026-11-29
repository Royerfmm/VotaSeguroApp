package com.votaseguro.voterregistry.application.port.in;

import com.votaseguro.voterregistry.domain.model.Voter;

public interface UpdateVoterUseCase {

    /**
     * Replaces the editable data of a voter. The national id cannot change. When the name or e-mail changes,
     * the auth account is updated first so the welcome e-mail goes to the right address.
     */
    Voter update(String nationalId, UpdateVoterCommand command, String transactionId, String requestedBy);

    /** Activates or deactivates the voter and its login account. */
    Voter changeStatus(String nationalId, boolean active, String transactionId, String requestedBy);

    /** The national id inside {@code voter} is ignored; the one in the path is used. */
    record UpdateVoterCommand(VoterFields voter, String pollingPlaceCode, Integer tableNumber) {
    }
}
