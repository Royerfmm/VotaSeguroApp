package com.votaseguro.candidate.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * A list (party or movement) that runs in one election. The ballot number is its position on the ballot.
 */
public record CandidateList(UUID id, UUID electionId, String name, String acronym, int ballotNumber, String color,
                            Instant createdAt, Instant updatedAt, Long version) {

    public CandidateList withDetails(String newName, String newAcronym, int newBallotNumber, String newColor,
                                     Long expectedVersion, Instant now) {
        return new CandidateList(id, electionId, newName, newAcronym, newBallotNumber, newColor, createdAt, now,
                expectedVersion == null ? version : expectedVersion);
    }
}
