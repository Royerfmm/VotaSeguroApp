package com.votaseguro.auth.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;

public record ChangeStatusRequest(@NotNull Boolean active) {
}
