package com.votaseguro.candidate.domain.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * What this service needs to know about an election, read from the election service on each request.
 *
 * @param status    DRAFT, SCHEDULED, OPEN, CLOSED or CANCELLED
 * @param positions the authorities elected, in ballot order
 */
public record ElectionSnapshot(UUID id, String code, String name, LocalDate votingDate, String status,
                               List<Position> positions) {

    public ElectionSnapshot {
        positions = positions == null ? List.of() : List.copyOf(positions);
    }

    /** An authority elected, for example "Rector". */
    public record Position(UUID id, String name, int displayOrder) {
    }

    public boolean isEditable() {
        return "DRAFT".equals(status);
    }

    /** Voters and polling officers see the ballot once the election is scheduled. */
    public boolean isPublished() {
        return !"DRAFT".equals(status) && !"CANCELLED".equals(status);
    }

    public Optional<Position> position(UUID positionId) {
        return positions.stream().filter(position -> position.id().equals(positionId)).findFirst();
    }
}
