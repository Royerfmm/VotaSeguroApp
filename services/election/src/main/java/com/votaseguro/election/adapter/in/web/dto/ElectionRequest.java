package com.votaseguro.election.adapter.in.web.dto;

import com.votaseguro.election.application.port.in.ElectionFields;
import com.votaseguro.election.domain.model.ElectionScope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Body of POST and PUT /v1/elections. The code is only read on creation. The voting date is a day such as
 * 2027-01-20; the voting hours are fixed (07:00 to 17:00 in Ecuador). The version is the one the client read; it
 * is ignored on creation. Positions are the authorities elected, in ballot order.
 */
public record ElectionRequest(
        @Pattern(regexp = "^[A-Za-z0-9-]{3,30}$", message = "use 3 to 30 letters, digits or hyphens") String code,
        @NotBlank @Size(min = 3, max = 120) String name,
        @Size(max = 500) String description,
        @NotNull ElectionScope scope,
        @Size(max = 20) String facultyCode,
        @NotNull LocalDate votingDate,
        @NotEmpty @Size(max = 10) List<@Valid @NotNull PositionRequest> positions,
        Long version) {

    public ElectionFields toFields() {
        return new ElectionFields(name, description, scope, facultyCode, votingDate, positions.stream()
                .map(position -> new ElectionFields.PositionField(position.id(), position.name())).toList());
    }

    /**
     * An authority to elect, in ballot order. Send the id of an existing position to keep it.
     */
    public record PositionRequest(UUID id, @NotBlank @Size(min = 2, max = 80) String name) {
    }
}
