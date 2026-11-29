package com.votaseguro.voterregistry.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * A registered voter. Identity, residence and faculty are managed by administrators; the voter can update the
 * contact data. The polling place and table stay empty until they are assigned (automatically, later).
 */
public record Voter(
        UUID id,
        NationalId nationalId,
        String firstName,
        String lastName,
        LocalDate birthDate,
        ContactInfo contact,
        Residence residence,
        String facultyCode,
        PollingPlace pollingPlace,
        Integer tableNumber,
        boolean active,
        AccountStatus accountStatus,
        UUID importId,
        Instant createdAt,
        Instant updatedAt) {

    public Voter {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nationalId, "nationalId");
        Objects.requireNonNull(firstName, "firstName");
        Objects.requireNonNull(lastName, "lastName");
        Objects.requireNonNull(birthDate, "birthDate");
        Objects.requireNonNull(contact, "contact");
        Objects.requireNonNull(accountStatus, "accountStatus");
        residence = residence == null ? Residence.EMPTY : residence;
        if (tableNumber != null && tableNumber < 1) {
            throw new IllegalArgumentException("tableNumber must be positive");
        }
        if ((pollingPlace == null) != (tableNumber == null)) {
            throw new IllegalArgumentException("pollingPlace and tableNumber are assigned together");
        }
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    public Voter withContact(ContactInfo newContact, Instant now) {
        return new Voter(id, nationalId, firstName, lastName, birthDate, newContact, residence, facultyCode,
                pollingPlace, tableNumber, active, accountStatus, importId, createdAt, now);
    }

    public Voter withDetails(VoterDetails details, PollingPlace newPlace, Integer newTable, Instant now) {
        return new Voter(id, nationalId, details.firstName(), details.lastName(), details.birthDate(),
                details.contact(), details.residence(), details.facultyCode(), newPlace, newTable, active,
                accountStatus, importId, createdAt, now);
    }

    public Voter withActive(boolean newActive, Instant now) {
        return new Voter(id, nationalId, firstName, lastName, birthDate, contact, residence, facultyCode,
                pollingPlace, tableNumber, newActive, accountStatus, importId, createdAt, now);
    }

    public Voter withAccountStatus(AccountStatus newStatus, Instant now) {
        return new Voter(id, nationalId, firstName, lastName, birthDate, contact, residence, facultyCode,
                pollingPlace, tableNumber, active, newStatus, importId, createdAt, now);
    }
}
