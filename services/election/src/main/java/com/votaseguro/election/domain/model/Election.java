package com.votaseguro.election.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * An election, held on one voting day, with the authorities (positions) it elects. startsAt and endsAt are the
 * opening and closing instants of that day. The version supports optimistic locking: two administrators editing
 * the same election cannot overwrite each other.
 */
public record Election(UUID id, String code, String name, String description, ElectionScope scope,
                       String facultyCode, LocalDate votingDate, Instant startsAt, Instant endsAt,
                       ElectionStatus status, List<ElectionPosition> positions, Instant createdAt,
                       Instant updatedAt, Long version) {

    public Election {
        positions = positions == null ? List.of() : List.copyOf(positions);
    }

    public Election withDetails(ElectionDetails details, Instant now) {
        return new Election(id, code, details.name(), details.description(), details.scope(),
                details.facultyCode(), details.votingDate(), details.startsAt(), details.endsAt(), status,
                details.positions(), createdAt, now, version);
    }

    public Election withStatus(ElectionStatus next, Instant now) {
        return new Election(id, code, name, description, scope, facultyCode, votingDate, startsAt, endsAt, next,
                positions, createdAt, now, version);
    }

    public Election withVersion(Long expectedVersion) {
        return new Election(id, code, name, description, scope, facultyCode, votingDate, startsAt, endsAt, status,
                positions, createdAt, updatedAt, expectedVersion);
    }
}
