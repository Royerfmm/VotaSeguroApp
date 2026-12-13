package com.votaseguro.candidate.application.port.out;

import com.votaseguro.candidate.domain.model.RegisteredVoter;
import java.util.Optional;

/**
 * The voter registry, called with the administrator's token.
 */
public interface VoterRegistryPort {

    Optional<RegisteredVoter> findVoter(String nationalId);
}
