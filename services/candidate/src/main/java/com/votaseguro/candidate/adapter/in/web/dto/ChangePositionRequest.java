package com.votaseguro.candidate.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Body of PUT /v1/candidates/{id}: moves the candidate to another authority of the election.
 */
public record ChangePositionRequest(@NotNull UUID positionId, Long version) {
}
