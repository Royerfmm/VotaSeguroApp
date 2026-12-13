package com.votaseguro.candidate.adapter.out.persistence;

import com.votaseguro.candidate.domain.model.CandidateList;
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
@Table(name = "candidate_lists")
public class CandidateListEntity {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "election_id", nullable = false, length = 36)
    private UUID electionId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 20)
    private String acronym;

    @Column(name = "ballot_number", nullable = false)
    private int ballotNumber;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 7)
    private String color;

    @Column(name = "transaction_id", length = 64)
    private String transactionId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected CandidateListEntity() {
    }

    static CandidateListEntity from(CandidateList list, String transactionId) {
        CandidateListEntity entity = new CandidateListEntity();
        entity.id = list.id();
        entity.electionId = list.electionId();
        entity.name = list.name();
        entity.acronym = list.acronym();
        entity.ballotNumber = list.ballotNumber();
        entity.color = list.color();
        entity.transactionId = transactionId;
        entity.createdAt = list.createdAt();
        entity.updatedAt = list.updatedAt();
        entity.version = list.version();
        return entity;
    }

    CandidateList toDomain() {
        return new CandidateList(id, electionId, name, acronym, ballotNumber, color, createdAt, updatedAt, version);
    }
}
