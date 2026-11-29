package com.votaseguro.voterregistry.adapter.in.web.dto;

import com.votaseguro.voterregistry.application.port.in.VoterFields;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Body to register (POST) or edit (PUT) a voter. Business rules (valid cedula, minimum age, catalog codes) are
 * checked by the application service, with the same rules as the bulk import. On PUT the national id is
 * optional and cannot change.
 */
public record VoterRequest(
        @Pattern(regexp = "\\d{10}", message = "must be 10 digits") String nationalId,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotNull LocalDate birthDate,
        @NotBlank @Size(max = 150) String email,
        @Size(max = 20) String phone,
        @NotNull ResidenceDto residence,
        @Size(max = 10) String facultyCode,
        @Size(max = 20) String pollingPlaceCode,
        @Min(1) @Max(9999) Integer tableNumber) {

    public VoterFields toFields() {
        return new VoterFields(nationalId, firstName, lastName, birthDate.toString(), email, phone,
                residence.parishCode(), residence.mainStreet(), residence.secondaryStreet(), residence.houseNumber(),
                residence.reference(), facultyCode);
    }

    public record ResidenceDto(
            @NotBlank @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String parishCode,
            @NotBlank @Size(max = 150) String mainStreet,
            @Size(max = 150) String secondaryStreet,
            @Size(max = 20) String houseNumber,
            @Size(max = 255) String reference) {
    }
}
