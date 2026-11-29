package com.votaseguro.voterregistry.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.voterregistry.application.port.in.VoterFields;
import com.votaseguro.voterregistry.application.port.out.DistrictCatalogPort;
import com.votaseguro.voterregistry.domain.exception.ExternalServiceUnavailableException;
import com.votaseguro.voterregistry.domain.model.FieldIssue;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class VoterValidatorTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneOffset.UTC);

    private final AtomicInteger catalogCalls = new AtomicInteger();
    private final DistrictCatalogPort catalog = new DistrictCatalogPort() {
        @Override
        public boolean parishExists(String parishCode) {
            catalogCalls.incrementAndGet();
            return "170150".equals(parishCode);
        }

        @Override
        public boolean facultyExists(String facultyCode) {
            catalogCalls.incrementAndGet();
            return "FICA".equals(facultyCode);
        }
    };
    private final VoterValidator validator = new VoterValidator(catalog, CLOCK);

    private static VoterFields fields(String nationalId, String birthDate, String email, String parish,
                                      String faculty) {
        return new VoterFields(nationalId, "  Ana  Maria ", "Torres", birthDate, email, "099 123 4567", parish,
                "Av. America", null, "N24-15", null, faculty);
    }

    @Test
    void acceptsAValidRowAndNormalizesIt() {
        VoterValidator.Outcome outcome = validator.validate(fields("1715034284", "17/05/2004", "Ana@UCE.edu.ec",
                "170150", "fica"));

        assertThat(outcome.valid()).isTrue();
        assertThat(outcome.details().firstName()).isEqualTo("Ana Maria");
        assertThat(outcome.details().birthDate()).isEqualTo(LocalDate.of(2004, 5, 17));
        assertThat(outcome.details().contact().email()).isEqualTo("ana@uce.edu.ec");
        assertThat(outcome.details().contact().phone()).isEqualTo("0991234567");
        assertThat(outcome.details().facultyCode()).isEqualTo("FICA");
    }

    @Test
    void reportsEveryBrokenFieldWithItsCode() {
        VoterValidator.Outcome outcome = validator.validate(new VoterFields("1712345676", "", "Torres", "2004-02-30",
                "no-email", "12", "999999", null, null, null, null, "XYZ"));

        assertThat(outcome.valid()).isFalse();
        assertThat(outcome.issues()).extracting(FieldIssue::field, FieldIssue::code).containsExactly(
                org.assertj.core.groups.Tuple.tuple("nationalId", "INVALID_NATIONAL_ID"),
                org.assertj.core.groups.Tuple.tuple("firstName", "REQUIRED"),
                org.assertj.core.groups.Tuple.tuple("birthDate", "INVALID_DATE"),
                org.assertj.core.groups.Tuple.tuple("email", "INVALID_EMAIL"),
                org.assertj.core.groups.Tuple.tuple("phone", "INVALID_PHONE"),
                org.assertj.core.groups.Tuple.tuple("parishCode", "UNKNOWN_PARISH"),
                org.assertj.core.groups.Tuple.tuple("mainStreet", "REQUIRED"),
                org.assertj.core.groups.Tuple.tuple("facultyCode", "UNKNOWN_FACULTY"));
    }

    @Test
    void rejectsVotersUnderSixteen() {
        VoterValidator.Outcome outcome = validator.validate(fields("1715034284", "2010-11-27", "a@uce.edu.ec",
                "170150", null));

        assertThat(outcome.issues()).extracting(FieldIssue::code).containsExactly("UNDERAGE_VOTER");
    }

    @Test
    void asksTheCatalogOncePerCode() {
        for (int i = 0; i < 5; i++) {
            validator.validate(fields("1715034284", "2004-05-17", "a@uce.edu.ec", "170150", "FICA"));
        }

        assertThat(catalogCalls).hasValue(2);
    }

    @Test
    void catalogOutageIsNotReportedAsAnUnknownCode() {
        VoterValidator failing = new VoterValidator(new DistrictCatalogPort() {
            @Override
            public boolean parishExists(String parishCode) {
                throw new ExternalServiceUnavailableException("voting-district", null);
            }

            @Override
            public boolean facultyExists(String facultyCode) {
                return true;
            }
        }, CLOCK);

        assertThatThrownBy(() -> failing.validate(fields("1715034284", "2004-05-17", "a@uce.edu.ec", "170150",
                null))).isInstanceOf(ExternalServiceUnavailableException.class);
    }
}
