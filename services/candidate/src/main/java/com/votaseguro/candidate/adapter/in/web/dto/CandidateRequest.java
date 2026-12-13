package com.votaseguro.candidate.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

/**
 * Body of POST /v1/candidate-lists/{id}/candidates. The names are taken from the voter registry.
 */
public record CandidateRequest(
        @NotNull @Pattern(regexp = "^\\d{10}$", message = "must be 10 digits") String nationalId,
        @NotNull UUID positionId) {
}
