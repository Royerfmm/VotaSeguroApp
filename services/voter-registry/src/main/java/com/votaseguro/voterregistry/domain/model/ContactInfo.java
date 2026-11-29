package com.votaseguro.voterregistry.domain.model;

/**
 * Contact details. The e-mail receives the welcome message with the username and temporary password.
 */
public record ContactInfo(String email, String phone) {
}
