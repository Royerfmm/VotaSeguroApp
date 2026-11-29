package com.votaseguro.voterregistry.domain.model;

import java.time.LocalDate;

/**
 * Validated personal data of a voter, shared by registration, editing and bulk import.
 */
public record VoterDetails(NationalId nationalId, String firstName, String lastName, LocalDate birthDate,
                           ContactInfo contact, Residence residence, String facultyCode) {
}
