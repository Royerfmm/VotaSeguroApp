package com.votaseguro.election.application.port.in;

import com.votaseguro.election.domain.model.ElectionScope;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Election data as received from a client, before the business rules are checked. The voting hours are fixed;
 * the client only picks the voting date. Positions come in ballot order.
 */
public record ElectionFields(String name, String description, ElectionScope scope, String facultyCode,
                             LocalDate votingDate, List<PositionField> positions) {

    /**
     * @param id the id of an existing position to keep it (and its candidates); null for a new one
     */
    public record PositionField(UUID id, String name) {
    }
}
