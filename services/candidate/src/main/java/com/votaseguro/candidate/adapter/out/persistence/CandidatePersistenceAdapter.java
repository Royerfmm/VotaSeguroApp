package com.votaseguro.candidate.adapter.out.persistence;

import com.votaseguro.candidate.adapter.in.web.TransactionIdFilter;
import com.votaseguro.candidate.application.port.out.CandidateListRepositoryPort;
import com.votaseguro.candidate.application.port.out.CandidateRepositoryPort;
import com.votaseguro.candidate.domain.model.Candidate;
import com.votaseguro.candidate.domain.model.CandidateList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores lists and candidates in MySQL. Each row keeps the transaction id of the request that last wrote it.
 */
@Component
class CandidatePersistenceAdapter implements CandidateListRepositoryPort, CandidateRepositoryPort {

    private final CandidateListJpaRepository listRepository;
    private final CandidateJpaRepository candidateRepository;

    CandidatePersistenceAdapter(CandidateListJpaRepository listRepository,
                                CandidateJpaRepository candidateRepository) {
        this.listRepository = listRepository;
        this.candidateRepository = candidateRepository;
    }

    @Override
    public CandidateList save(CandidateList list) {
        return listRepository.saveAndFlush(CandidateListEntity.from(list, currentTransactionId())).toDomain();
    }

    @Override
    public Optional<CandidateList> findById(UUID id) {
        return listRepository.findById(id).map(CandidateListEntity::toDomain);
    }

    @Override
    public List<CandidateList> findByElection(UUID electionId) {
        return listRepository.findByElectionId(electionId).stream().map(CandidateListEntity::toDomain).toList();
    }

    @Override
    public void delete(UUID id) {
        listRepository.deleteById(id);
    }

    @Override
    public Candidate save(Candidate candidate) {
        return candidateRepository.saveAndFlush(CandidateEntity.from(candidate, currentTransactionId())).toDomain();
    }

    @Override
    public Optional<Candidate> findCandidate(UUID id) {
        return candidateRepository.findById(id).map(CandidateEntity::toDomain);
    }

    @Override
    public List<Candidate> findByList(UUID listId) {
        return candidateRepository.findByListId(listId).stream().map(CandidateEntity::toDomain).toList();
    }

    @Override
    public List<Candidate> findCandidatesByElection(UUID electionId) {
        return candidateRepository.findByElectionId(electionId).stream().map(CandidateEntity::toDomain).toList();
    }

    @Override
    public boolean existsInElection(UUID electionId, String nationalId) {
        return candidateRepository.existsByElectionIdAndNationalId(electionId, nationalId);
    }

    @Override
    public void deleteCandidate(UUID id) {
        candidateRepository.deleteById(id);
    }

    @Override
    @Transactional
    public void deleteByList(UUID listId) {
        candidateRepository.deleteByListId(listId);
    }

    private static String currentTransactionId() {
        return MDC.get(TransactionIdFilter.MDC_KEY);
    }
}
