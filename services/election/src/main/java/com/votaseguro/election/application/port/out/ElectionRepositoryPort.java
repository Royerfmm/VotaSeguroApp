package com.votaseguro.election.application.port.out;

import com.votaseguro.election.application.port.in.PageResult;
import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ElectionRepositoryPort {

    Election save(Election election);

    Optional<Election> findById(UUID id);

    boolean existsByCode(String code);

    PageResult<Election> search(ElectionStatus status, String text, int page, int size);

    List<Election> findByStatuses(Collection<ElectionStatus> statuses);

    /** Elections in the given status whose start (OPEN) or end (CLOSED) time already passed. */
    List<Election> findDue(ElectionStatus status, boolean byStart, Instant now);

    /**
     * Moves an election only if it is still in the expected status, so several hosts running the scheduler at
     * the same time change it once.
     *
     * @return true if this call changed it
     */
    boolean compareAndSetStatus(UUID id, ElectionStatus expected, ElectionStatus next, Instant now,
                                String transactionId);
}
