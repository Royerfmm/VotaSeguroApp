package com.votaseguro.voterregistry.application.port.out;

import com.votaseguro.voterregistry.application.port.in.PageResult;
import com.votaseguro.voterregistry.application.port.in.SearchVotersUseCase.VoterSearchCriteria;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.domain.model.VoterImport.AccountProgress;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface VoterRepositoryPort {

    Voter save(Voter voter);

    Optional<Voter> findByNationalId(NationalId nationalId);

    boolean existsByNationalId(NationalId nationalId);

    /** Returns which of the given national ids are already registered. */
    Set<String> findExistingNationalIds(Collection<String> nationalIds);

    PageResult<Voter> search(VoterSearchCriteria criteria, int page, int size);

    List<NationalId> findNationalIdsByAccountStatus(Collection<AccountStatus> statuses, int limit);

    AccountProgress countAccountsByImport(UUID importId);
}
