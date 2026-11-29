package com.votaseguro.voterregistry.application.port.out;

import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.domain.model.VoterImport;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VoterImportRepositoryPort {

    /** Stores the import report and its new voters in one transaction: all of them or none. */
    VoterImport saveWithVoters(VoterImport voterImport, List<Voter> newVoters);

    Optional<VoterImport> findById(UUID id);
}
