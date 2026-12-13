package com.votaseguro.election.adapter.in.web.dto;

import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionPosition;
import com.votaseguro.election.domain.model.ElectionScope;
import com.votaseguro.election.domain.model.ElectionStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * @param votingDate the voting day; startsAt and endsAt are its opening and closing instants (UTC)
 * @param positions  the authorities elected, in ballot order
 * @param editable true while the election is a DRAFT: its data, lists and candidates can change
 */
public record ElectionResponse(UUID id, String code, String name, String description, ElectionScope scope,
                               String facultyCode, LocalDate votingDate, Instant startsAt, Instant endsAt,
                               ElectionStatus status, List<ElectionPosition> positions,
                               boolean editable, Instant createdAt, Instant updatedAt, Long version) {

    public static ElectionResponse from(Election election) {
        return new ElectionResponse(election.id(), election.code(), election.name(), election.description(),
                election.scope(), election.facultyCode(), election.votingDate(), election.startsAt(),
                election.endsAt(), election.status(), election.positions(), election.status().isEditable(),
                election.createdAt(), election.updatedAt(), election.version());
    }
}
