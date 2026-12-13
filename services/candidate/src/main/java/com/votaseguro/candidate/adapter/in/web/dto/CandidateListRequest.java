package com.votaseguro.candidate.adapter.in.web.dto;

import com.votaseguro.candidate.application.port.in.ManageCandidateListsUseCase.ListFields;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Body of POST and PUT /v1/candidate-lists. The election id is only read on creation; the version is the one the
 * client read and is only read on update. The color is the list's color on the ballot, for example #C62828.
 */
public record CandidateListRequest(
        UUID electionId,
        @NotBlank @Size(min = 2, max = 120) String name,
        @Size(max = 20) String acronym,
        @NotNull @Min(1) @Max(99) Integer ballotNumber,
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "use a color like #C62828") String color,
        Long version) {

    public ListFields toFields() {
        return new ListFields(name, acronym, ballotNumber, color);
    }
}
