package com.votaseguro.election.adapter.out.persistence;

import com.votaseguro.election.domain.model.ElectionStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ElectionJpaRepository extends JpaRepository<ElectionEntity, UUID>,
        JpaSpecificationExecutor<ElectionEntity> {

    boolean existsByCode(String code);

    List<ElectionEntity> findByStatusInOrderByStartsAtAsc(Collection<ElectionStatus> statuses);

    List<ElectionEntity> findByStatusAndStartsAtLessThanEqual(ElectionStatus status, Instant now);

    List<ElectionEntity> findByStatusAndEndsAtLessThanEqual(ElectionStatus status, Instant now);

    /** Conditional update: only one of several hosts running the scheduler changes the row. */
    @Modifying
    @Query("""
            update ElectionEntity e
               set e.status = :next, e.updatedAt = :now, e.version = e.version + 1, e.transactionId = :transactionId
             where e.id = :id and e.status = :expected""")
    int compareAndSetStatus(@Param("id") UUID id, @Param("expected") ElectionStatus expected,
                            @Param("next") ElectionStatus next, @Param("now") Instant now,
                            @Param("transactionId") String transactionId);
}
