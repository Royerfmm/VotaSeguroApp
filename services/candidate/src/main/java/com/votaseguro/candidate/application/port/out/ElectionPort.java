package com.votaseguro.candidate.application.port.out;

import com.votaseguro.candidate.domain.model.ElectionSnapshot;
import java.util.Optional;
import java.util.UUID;

/**
 * The election service, called with the caller's token.
 */
public interface ElectionPort {

    Optional<ElectionSnapshot> findElection(UUID electionId);
}
