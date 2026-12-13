package com.votaseguro.election.adapter.out.persistence;

import com.votaseguro.election.adapter.in.web.TransactionIdFilter;
import com.votaseguro.election.application.port.in.PageResult;
import com.votaseguro.election.application.port.out.ElectionRepositoryPort;
import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionStatus;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class ElectionPersistenceAdapter implements ElectionRepositoryPort {

    private final ElectionJpaRepository repository;

    ElectionPersistenceAdapter(ElectionJpaRepository repository) {
        this.repository = repository;
    }

    /**
     * Inserts a new election or updates the stored one. The version the caller read must still be the stored one;
     * otherwise someone else saved in between and the change is refused.
     */
    @Override
    @Transactional
    public Election save(Election election) {
        String transactionId = currentTransactionId();
        ElectionEntity entity = repository.findById(election.id()).orElse(null);
        if (entity == null) {
            return repository.saveAndFlush(ElectionEntity.create(election, transactionId)).toDomain();
        }
        if (election.version() != null && !election.version().equals(entity.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(ElectionEntity.class, election.id());
        }
        entity.apply(election, transactionId);
        return repository.saveAndFlush(entity).toDomain();
    }

    @Override
    public Optional<Election> findById(UUID id) {
        return repository.findById(id).map(ElectionEntity::toDomain);
    }

    @Override
    public boolean existsByCode(String code) {
        return repository.existsByCode(code);
    }

    @Override
    public PageResult<Election> search(ElectionStatus status, String text, int page, int size) {
        Specification<ElectionEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (text != null) {
                String pattern = "%" + text.toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("code")), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<ElectionEntity> result = repository.findAll(spec,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startsAt")));
        return new PageResult<>(result.getContent().stream().map(ElectionEntity::toDomain).toList(), page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    @Override
    public List<Election> findByStatuses(Collection<ElectionStatus> statuses) {
        return repository.findByStatusInOrderByStartsAtAsc(statuses).stream().map(ElectionEntity::toDomain).toList();
    }

    @Override
    public List<Election> findDue(ElectionStatus status, boolean byStart, Instant now) {
        List<ElectionEntity> due = byStart ? repository.findByStatusAndStartsAtLessThanEqual(status, now)
                : repository.findByStatusAndEndsAtLessThanEqual(status, now);
        return due.stream().map(ElectionEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public boolean compareAndSetStatus(UUID id, ElectionStatus expected, ElectionStatus next, Instant now,
                                       String transactionId) {
        return repository.compareAndSetStatus(id, expected, next, now, transactionId) == 1;
    }

    /** The id of the request (or scheduler run) that wrote the row, kept in its transaction_id column. */
    private static String currentTransactionId() {
        return MDC.get(TransactionIdFilter.MDC_KEY);
    }
}
