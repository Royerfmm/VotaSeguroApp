package com.votaseguro.auth.adapter.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Sent by the voter registry when a voter is registered. The username is the voter's national id.
 */
public record CreateVoterAccountRequest(
        @NotBlank @Pattern(regexp = "\\d{10}", message = "must be 10 digits") String username,
        @NotBlank @Size(max = 200) String fullName,
        @NotBlank @Email @Size(max = 150) String email) {
}
