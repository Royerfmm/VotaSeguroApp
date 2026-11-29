package com.votaseguro.voterregistry.adapter.in.web.dto;

import com.votaseguro.voterregistry.domain.model.Residence;
import com.votaseguro.voterregistry.domain.model.Voter;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A voter as returned by the API. {@code address} is the residence in one line; {@code pollingPlace} and
 * {@code tableNumber} are null until they are assigned.
 */
public record VoterResponse(
        UUID id,
        String nationalId,
        String firstName,
        String lastName,
        LocalDate birthDate,
        String email,
        String phone,
        ResidenceResponse residence,
        String address,
        String facultyCode,
        PollingPlaceResponse pollingPlace,
        Integer tableNumber,
        boolean active,
        String accountStatus,
        Instant createdAt,
        Instant updatedAt) {

    public static VoterResponse from(Voter voter) {
        Residence residence = voter.residence();
        return new VoterResponse(voter.id(), voter.nationalId().value(), voter.firstName(), voter.lastName(),
                voter.birthDate(), voter.contact().email(), voter.contact().phone(),
                new ResidenceResponse(residence.parishCode(), residence.mainStreet(), residence.secondaryStreet(),
                        residence.houseNumber(), residence.reference()),
                residence.summary(), voter.facultyCode(),
                voter.pollingPlace() == null ? null : PollingPlaceResponse.from(voter.pollingPlace()),
                voter.tableNumber(), voter.active(), voter.accountStatus().name(), voter.createdAt(),
                voter.updatedAt());
    }

    public record ResidenceResponse(String parishCode, String mainStreet, String secondaryStreet, String houseNumber,
                                    String reference) {
    }
}
