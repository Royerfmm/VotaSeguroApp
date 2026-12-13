package com.votaseguro.election.support;

import com.votaseguro.election.application.port.in.PageResult;
import com.votaseguro.election.application.port.out.ElectionRepositoryPort;
import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Election repository kept in memory for unit tests of the application service.
 */
public class InMemoryElections implements ElectionRepositoryPort {

    public final Map<UUID, Election> store = new ConcurrentHashMap<>();

    @Override
    public Election save(Election election) {
        long version = election.version() == null ? 0 : election.version() + 1;
        Election saved = new Election(election.id(), election.code(), election.name(), election.description(),
                election.scope(), election.facultyCode(), election.votingDate(), election.startsAt(), election.endsAt(),
                election.status(), election.positions(),
                election.createdAt(), election.updatedAt(), version);
        store.put(saved.id(), saved);
        return saved;
    }

    @Override
    public Optional<Election> findById(UUID id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsByCode(String code) {
        return store.values().stream().anyMatch(e -> e.code().equals(code));
    }

    @Override
    public PageResult<Election> search(ElectionStatus status, String text, int page, int size) {
        List<Election> all = store.values().stream()
                .filter(e -> status == null || e.status() == status)
                .filter(e -> text == null || e.name().toLowerCase().contains(text.toLowerCase()))
                .toList();
        List<Election> items = all.stream().skip((long) page * size).limit(size).toList();
        return new PageResult<>(items, page, size, all.size(), (all.size() + size - 1) / size);
    }

    @Override
    public List<Election> findByStatuses(Collection<ElectionStatus> statuses) {
        return store.values().stream().filter(e -> statuses.contains(e.status()))
                .sorted(Comparator.comparing(Election::startsAt)).toList();
    }

    @Override
    public List<Election> findDue(ElectionStatus status, boolean byStart, Instant now) {
        return store.values().stream().filter(e -> e.status() == status)
                .filter(e -> !(byStart ? e.startsAt() : e.endsAt()).isAfter(now)).toList();
    }

    @Override
    public boolean compareAndSetStatus(UUID id, ElectionStatus expected, ElectionStatus next, Instant now,
                                       String transactionId) {
        Election current = store.get(id);
        if (current == null || current.status() != expected) {
            return false;
        }
        store.put(id, current.withStatus(next, now));
        return true;
    }
}
