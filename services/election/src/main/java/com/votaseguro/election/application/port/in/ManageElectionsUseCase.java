package com.votaseguro.election.application.port.in;

import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionStatus;
import java.util.UUID;

/**
 * Administrator operations on elections.
 */
public interface ManageElectionsUseCase {

    Election create(String code, ElectionFields fields, String transactionId, String requestedBy);

    Election update(UUID id, ElectionFields fields, Long expectedVersion, String transactionId, String requestedBy);

    Election changeStatus(UUID id, ElectionStatus next, String transactionId, String requestedBy);
}
