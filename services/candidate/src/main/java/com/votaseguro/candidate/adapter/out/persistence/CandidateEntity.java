package com.votaseguro.candidate.adapter.out.persistence;

import com.votaseguro.candidate.domain.model.Candidate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "candidates")
public class CandidateEntity {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "list_id", nullable = false, length = 36)
    private UUID listId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "election_id", nullable = false, length = 36)
    private UUID electionId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "position_id", nullable = false, length = 36)
    private UUID positionId;

    @Column(name = "position_name", nullable = false, length = 80)
    private String positionName;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "national_id", nullable = false, length = 10)
    private String nationalId;

    @Column(name = "first_names", nullable = false, length = 100)
    private String firstNames;

    @Column(name = "last_names", nullable = false, length = 100)
    private String lastNames;

    @Column(name = "transaction_id", length = 64)
    private String transactionId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected CandidateEntity() {
    }

    static CandidateEntity from(Candidate candidate, String transactionId) {
        CandidateEntity entity = new CandidateEntity();
        entity.id = candidate.id();
        entity.listId = candidate.listId();
        entity.electionId = candidate.electionId();
        entity.positionId = candidate.positionId();
        entity.positionName = candidate.positionName();
        entity.nationalId = candidate.nationalId();
        entity.firstNames = candidate.firstNames();
        entity.lastNames = candidate.lastNames();
        entity.transactionId = transactionId;
        entity.createdAt = candidate.createdAt();
        entity.updatedAt = candidate.updatedAt();
        entity.version = candidate.version();
        return entity;
    }

    Candidate toDomain() {
        return new Candidate(id, listId, electionId, positionId, positionName, nationalId, firstNames, lastNames,
                createdAt, updatedAt, version);
    }
}
