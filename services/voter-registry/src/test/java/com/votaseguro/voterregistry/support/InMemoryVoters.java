package com.votaseguro.voterregistry.support;

import com.votaseguro.voterregistry.application.port.in.PageResult;
import com.votaseguro.voterregistry.application.port.in.SearchVotersUseCase.VoterSearchCriteria;
import com.votaseguro.voterregistry.application.port.out.VoterImportRepositoryPort;
import com.votaseguro.voterregistry.application.port.out.VoterRepositoryPort;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.domain.model.VoterImport;
import com.votaseguro.voterregistry.domain.model.VoterImport.AccountProgress;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * In-memory voter and import storage for application service tests.
 */
public class InMemoryVoters implements VoterRepositoryPort, VoterImportRepositoryPort {

    public final Map<String, Voter> voters = new ConcurrentHashMap<>();
    public final Map<UUID, VoterImport> imports = new ConcurrentHashMap<>();

    @Override
    public Voter save(Voter voter) {
        voters.put(voter.nationalId().value(), voter);
        return voter;
    }

    @Override
    public Optional<Voter> findByNationalId(NationalId nationalId) {
        return Optional.ofNullable(voters.get(nationalId.value()));
    }

    @Override
    public boolean existsByNationalId(NationalId nationalId) {
        return voters.containsKey(nationalId.value());
    }

    @Override
    public Set<String> findExistingNationalIds(Collection<String> nationalIds) {
        return nationalIds.stream().filter(voters::containsKey).collect(Collectors.toSet());
    }

    @Override
    public PageResult<Voter> search(VoterSearchCriteria criteria, int page, int size) {
        List<Voter> all = List.copyOf(voters.values());
        return new PageResult<>(all, page, size, all.size(), 1);
    }

    @Override
    public List<NationalId> findNationalIdsByAccountStatus(Collection<AccountStatus> statuses, int limit) {
        return voters.values().stream().filter(v -> statuses.contains(v.accountStatus())).map(Voter::nationalId)
                .limit(limit).toList();
    }

    @Override
    public AccountProgress countAccountsByImport(UUID importId) {
        Map<AccountStatus, Long> counts = voters.values().stream()
                .filter(v -> Objects.equals(v.importId(), importId))
                .collect(Collectors.groupingBy(Voter::accountStatus, Collectors.counting()));
        return new AccountProgress(counts.getOrDefault(AccountStatus.PENDING, 0L),
                counts.getOrDefault(AccountStatus.CREATED, 0L), counts.getOrDefault(AccountStatus.FAILED, 0L));
    }

    @Override
    public VoterImport saveWithVoters(VoterImport voterImport, List<Voter> newVoters) {
        imports.put(voterImport.id(), voterImport);
        newVoters.forEach(this::save);
        return voterImport;
    }

    @Override
    public Optional<VoterImport> findById(UUID id) {
        return Optional.ofNullable(imports.get(id));
    }
}
