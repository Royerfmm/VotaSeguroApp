package com.votaseguro.voterregistry.adapter.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Contact data the voter can change from the mobile app. A missing e-mail keeps the current one.
 */
public record UpdateContactRequest(
        @Email @Size(max = 150) String email,
        @Pattern(regexp = "\\+?\\d{7,15}", message = "must be 7 to 15 digits") String phone) {
}
