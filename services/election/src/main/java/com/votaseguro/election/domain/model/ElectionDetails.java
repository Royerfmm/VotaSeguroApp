package com.votaseguro.election.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * The editable data of an election, already validated.
 */
public record ElectionDetails(String name, String description, ElectionScope scope, String facultyCode,
                              LocalDate votingDate, Instant startsAt, Instant endsAt,
                              List<ElectionPosition> positions) {
}
