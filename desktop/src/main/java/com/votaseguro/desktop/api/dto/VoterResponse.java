package com.votaseguro.desktop.api.dto;

import java.time.LocalDate;

/**
 * The voter fields the officer needs to verify identity. The service also returns the polling place, residence
 * and contact data, which the desktop app ignores on purpose: the polling place belongs to the voter's mobile app.
 *
 * @param active false when an administrator deactivated the voter; an inactive voter cannot vote
 */
public record VoterResponse(String id, String nationalId, String firstName, String lastName, LocalDate birthDate,
                            boolean active) {

    public String fullName() {
        return firstName + " " + lastName;
    }
}
