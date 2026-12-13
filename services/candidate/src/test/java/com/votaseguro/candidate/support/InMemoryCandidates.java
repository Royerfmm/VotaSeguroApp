package com.votaseguro.candidate.support;

import com.votaseguro.candidate.application.port.out.CandidateListRepositoryPort;
import com.votaseguro.candidate.application.port.out.CandidateRepositoryPort;
import com.votaseguro.candidate.domain.model.Candidate;
import com.votaseguro.candidate.domain.model.CandidateList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lists and candidates kept in memory for unit tests of the application service.
 */
public class InMemoryCandidates implements CandidateListRepositoryPort, CandidateRepositoryPort {

    public final Map<UUID, CandidateList> lists = new ConcurrentHashMap<>();
    public final Map<UUID, Candidate> candidates = new ConcurrentHashMap<>();

    @Override
    public CandidateList save(CandidateList list) {
        lists.put(list.id(), list);
        return list;
    }

    @Override
    public Optional<CandidateList> findById(UUID id) {
        return Optional.ofNullable(lists.get(id));
    }

    @Override
    public List<CandidateList> findByElection(UUID electionId) {
        return lists.values().stream().filter(l -> l.electionId().equals(electionId)).toList();
    }

    @Override
    public void delete(UUID id) {
        lists.remove(id);
    }

    @Override
    public Candidate save(Candidate candidate) {
        candidates.put(candidate.id(), candidate);
        return candidate;
    }

    @Override
    public Optional<Candidate> findCandidate(UUID id) {
        return Optional.ofNullable(candidates.get(id));
    }

    @Override
    public List<Candidate> findByList(UUID listId) {
        return candidates.values().stream().filter(c -> c.listId().equals(listId)).toList();
    }

    @Override
    public List<Candidate> findCandidatesByElection(UUID electionId) {
        return candidates.values().stream().filter(c -> c.electionId().equals(electionId)).toList();
    }

    @Override
    public boolean existsInElection(UUID electionId, String nationalId) {
        return candidates.values().stream()
                .anyMatch(c -> c.electionId().equals(electionId) && c.nationalId().equals(nationalId));
    }

    @Override
    public void deleteCandidate(UUID id) {
        candidates.remove(id);
    }

    @Override
    public void deleteByList(UUID listId) {
        candidates.values().removeIf(c -> c.listId().equals(listId));
    }
}
