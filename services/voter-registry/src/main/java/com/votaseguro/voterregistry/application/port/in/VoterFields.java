package com.votaseguro.voterregistry.application.port.in;

/**
 * Raw values of a voter record, as typed in the web form or read from an import file.
 * Dates use yyyy-MM-dd or dd/MM/yyyy.
 */
public record VoterFields(
        String nationalId,
        String firstName,
        String lastName,
        String birthDate,
        String email,
        String phone,
        String parishCode,
        String mainStreet,
        String secondaryStreet,
        String houseNumber,
        String addressReference,
        String facultyCode) {
}
