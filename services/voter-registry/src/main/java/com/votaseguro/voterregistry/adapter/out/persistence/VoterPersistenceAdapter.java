package com.votaseguro.voterregistry.adapter.out.persistence;

import com.votaseguro.voterregistry.application.port.in.PageResult;
import com.votaseguro.voterregistry.application.port.in.SearchVotersUseCase.VoterSearchCriteria;
import com.votaseguro.voterregistry.application.port.out.VoterRepositoryPort;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.ContactInfo;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.Residence;
import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.domain.model.VoterImport.AccountProgress;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

@Component
class VoterPersistenceAdapter implements VoterRepositoryPort {

    /** PostgreSQL accepts many parameters, but large IN lists are split to keep statements small. */
    private static final int IN_CHUNK = 1000;

    private final VoterJpaRepository repository;

    VoterPersistenceAdapter(VoterJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Voter save(Voter voter) {
        return toDomain(repository.save(toEntity(voter)));
    }

    @Override
    public Optional<Voter> findByNationalId(NationalId nationalId) {
        return repository.findByNationalId(nationalId.value()).map(VoterPersistenceAdapter::toDomain);
    }

    @Override
    public boolean existsByNationalId(NationalId nationalId) {
        return repository.existsByNationalId(nationalId.value());
    }

    @Override
    public Set<String> findExistingNationalIds(Collection<String> nationalIds) {
        List<String> all = List.copyOf(new HashSet<>(nationalIds));
        Set<String> existing = new HashSet<>();
        for (int from = 0; from < all.size(); from += IN_CHUNK) {
            existing.addAll(repository.findExistingNationalIds(all.subList(from, Math.min(all.size(),
                    from + IN_CHUNK))));
        }
        return existing;
    }

    @Override
    public PageResult<Voter> search(VoterSearchCriteria criteria, int page, int size) {
        Page<VoterEntity> result = repository.findAll(VoterSpecifications.matching(criteria),
                PageRequest.of(page, size, Sort.by("lastName", "firstName", "nationalId")));
        return new PageResult<>(result.getContent().stream().map(VoterPersistenceAdapter::toDomain).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public List<NationalId> findNationalIdsByAccountStatus(Collection<AccountStatus> statuses, int limit) {
        return repository.findNationalIdsByAccountStatus(statuses, PageRequest.of(0, limit)).stream()
                .map(NationalId::new)
                .toList();
    }

    @Override
    public AccountProgress countAccountsByImport(UUID importId) {
        Map<AccountStatus, Long> counts = new EnumMap<>(AccountStatus.class);
        for (Object[] row : repository.countAccountStatusByImport(importId)) {
            counts.put((AccountStatus) row[0], (Long) row[1]);
        }
        return new AccountProgress(counts.getOrDefault(AccountStatus.PENDING, 0L),
                counts.getOrDefault(AccountStatus.CREATED, 0L), counts.getOrDefault(AccountStatus.FAILED, 0L));
    }

    static VoterEntity toEntity(Voter voter) {
        Residence residence = voter.residence();
        return new VoterEntity(voter.id(), voter.nationalId().value(), voter.firstName(), voter.lastName(),
                voter.birthDate(), voter.contact().email(), voter.contact().phone(), residence.parishCode(),
                residence.mainStreet(), residence.secondaryStreet(), residence.houseNumber(), residence.reference(),
                voter.facultyCode(),
                voter.pollingPlace() == null ? null : PollingPlacePersistenceAdapter.toEntity(voter.pollingPlace()),
                voter.tableNumber(), voter.active(), voter.accountStatus(), voter.importId(), voter.createdAt(),
                voter.updatedAt());
    }

    static Voter toDomain(VoterEntity entity) {
        return new Voter(entity.getId(), new NationalId(entity.getNationalId()), entity.getFirstName(),
                entity.getLastName(), entity.getBirthDate(), new ContactInfo(entity.getEmail(), entity.getPhone()),
                new Residence(entity.getParishCode(), entity.getMainStreet(), entity.getSecondaryStreet(),
                        entity.getHouseNumber(), entity.getAddressReference()),
                entity.getFacultyCode(),
                entity.getPollingPlace() == null ? null
                        : PollingPlacePersistenceAdapter.toDomain(entity.getPollingPlace()),
                entity.getTableNumber(), entity.isActive(), entity.getAccountStatus(), entity.getImportId(),
                entity.getCreatedAt(), entity.getUpdatedAt());
    }
}
