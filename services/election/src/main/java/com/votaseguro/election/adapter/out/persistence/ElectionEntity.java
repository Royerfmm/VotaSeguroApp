package com.votaseguro.election.adapter.out.persistence;

import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionPosition;
import com.votaseguro.election.domain.model.ElectionScope;
import com.votaseguro.election.domain.model.ElectionStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "elections")
public class ElectionEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ElectionScope scope;

    @Column(name = "faculty_code", length = 20)
    private String facultyCode;

    @Column(name = "voting_date", nullable = false)
    private LocalDate votingDate;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ElectionStatus status;

    @Column(name = "transaction_id", length = 64)
    private String transactionId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "election", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("displayOrder")
    private List<ElectionPositionEntity> positions = new ArrayList<>();

    protected ElectionEntity() {
    }

    static ElectionEntity create(Election election, String transactionId) {
        ElectionEntity entity = new ElectionEntity();
        entity.id = election.id();
        entity.code = election.code();
        entity.createdAt = election.createdAt();
        entity.apply(election, transactionId);
        return entity;
    }

    Long getVersion() {
        return version;
    }

    /**
     * Copies the editable data and the status onto this managed entity. Positions are updated in place by id, so
     * their rows (and the candidates that point to them) are kept.
     */
    void apply(Election election, String transactionId) {
        name = election.name();
        description = election.description();
        scope = election.scope();
        facultyCode = election.facultyCode();
        votingDate = election.votingDate();
        startsAt = election.startsAt();
        endsAt = election.endsAt();
        status = election.status();
        updatedAt = election.updatedAt();
        this.transactionId = transactionId;
        Map<UUID, ElectionPosition> wanted = new LinkedHashMap<>();
        election.positions().forEach(position -> wanted.put(position.id(), position));
        positions.removeIf(existing -> !wanted.containsKey(existing.getId()));
        for (ElectionPosition position : wanted.values()) {
            positions.stream().filter(existing -> existing.getId().equals(position.id())).findFirst()
                    .ifPresentOrElse(existing -> existing.update(position),
                            () -> positions.add(new ElectionPositionEntity(this, position)));
        }
    }

    Election toDomain() {
        List<ElectionPosition> domainPositions = positions.stream().map(ElectionPositionEntity::toDomain)
                .sorted(Comparator.comparingInt(ElectionPosition::displayOrder)).toList();
        return new Election(id, code, name, description, scope, facultyCode, votingDate, startsAt, endsAt, status,
                domainPositions, createdAt, updatedAt, version);
    }
}
