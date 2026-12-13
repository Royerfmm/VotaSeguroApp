package com.votaseguro.candidate.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * A person who runs on a list for one authority (position) of the election. A list presents at most one candidate
 * per position, and a person runs only once per election. The position name is kept as it was when the candidate
 * was added, for reports; the position id links to the election service.
 */
public record Candidate(UUID id, UUID listId, UUID electionId, UUID positionId, String positionName,
                        String nationalId, String firstNames, String lastNames, Instant createdAt, Instant updatedAt,
                        Long version) {

    public String fullName() {
        return firstNames + " " + lastNames;
    }

    public Candidate withPosition(UUID newPositionId, String newPositionName, Long expectedVersion, Instant now) {
        return new Candidate(id, listId, electionId, newPositionId, newPositionName, nationalId, firstNames, lastNames,
                createdAt, now, expectedVersion == null ? version : expectedVersion);
    }
}
