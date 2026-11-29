package com.votaseguro.voterregistry.application.service;

import com.votaseguro.voterregistry.application.port.in.VoterFields;
import com.votaseguro.voterregistry.application.port.out.DistrictCatalogPort;
import com.votaseguro.voterregistry.domain.model.ContactInfo;
import com.votaseguro.voterregistry.domain.model.FieldIssue;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.Residence;
import com.votaseguro.voterregistry.domain.model.VoterDetails;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Validates the raw fields of a voter. Registration, editing and bulk import use the same rules, so a row that
 * passes the import also passes the web form.
 * <p>
 * Catalog lookups are remembered per validator instance: an import with thousands of rows asks the voting
 * district service once per distinct parish or faculty.
 */
class VoterValidator {

    /** Minimum voting age in Ecuador (voting is optional from 16). */
    static final int MINIMUM_VOTING_AGE = 16;

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE = Pattern.compile("^\\+?\\d{7,15}$");
    private static final Pattern PARISH_CODE = Pattern.compile("^\\d{6}$");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DAY_FIRST = DateTimeFormatter.ofPattern("d/M/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private final DistrictCatalogPort catalog;
    private final Clock clock;
    private final Map<String, Boolean> knownParishes = new ConcurrentHashMap<>();
    private final Map<String, Boolean> knownFaculties = new ConcurrentHashMap<>();

    VoterValidator(DistrictCatalogPort catalog, Clock clock) {
        this.catalog = catalog;
        this.clock = clock;
    }

    /** Valid details, or the list of issues when at least one field is wrong. */
    record Outcome(VoterDetails details, List<FieldIssue> issues) {

        boolean valid() {
            return issues.isEmpty();
        }
    }

    Outcome validate(VoterFields fields) {
        List<FieldIssue> issues = new ArrayList<>();
        String nationalIdText = clean(fields.nationalId());
        NationalId nationalId = null;
        if (required("nationalId", nationalIdText, issues)) {
            if (NationalId.isValid(nationalIdText)) {
                nationalId = new NationalId(nationalIdText);
            } else {
                issues.add(new FieldIssue("nationalId", "INVALID_NATIONAL_ID",
                        "The national id is not a valid Ecuadorian cedula"));
            }
        }
        String firstName = text("firstName", fields.firstName(), 100, true, issues);
        String lastName = text("lastName", fields.lastName(), 100, true, issues);
        LocalDate birthDate = birthDate(fields.birthDate(), issues);
        String email = text("email", fields.email(), 150, true, issues);
        if (email != null && !EMAIL.matcher(email).matches()) {
            issues.add(new FieldIssue("email", "INVALID_EMAIL", "The e-mail address is not valid"));
        }
        String phone = text("phone", fields.phone(), 20, false, issues);
        if (phone != null) {
            phone = phone.replace(" ", "").replace("-", "");
            if (!PHONE.matcher(phone).matches()) {
                issues.add(new FieldIssue("phone", "INVALID_PHONE", "The phone must have 7 to 15 digits"));
            }
        }
        String parishCode = text("parishCode", fields.parishCode(), 6, true, issues);
        if (parishCode != null && (!PARISH_CODE.matcher(parishCode).matches() || !parishExists(parishCode))) {
            issues.add(new FieldIssue("parishCode", "UNKNOWN_PARISH", "The parish code is not in the catalog"));
        }
        String mainStreet = text("mainStreet", fields.mainStreet(), 150, true, issues);
        String secondaryStreet = text("secondaryStreet", fields.secondaryStreet(), 150, false, issues);
        String houseNumber = text("houseNumber", fields.houseNumber(), 20, false, issues);
        String reference = text("addressReference", fields.addressReference(), 255, false, issues);
        String facultyCode = text("facultyCode", fields.facultyCode(), 10, false, issues);
        if (facultyCode != null) {
            facultyCode = facultyCode.toUpperCase(Locale.ROOT);
            if (!facultyExists(facultyCode)) {
                issues.add(new FieldIssue("facultyCode", "UNKNOWN_FACULTY",
                        "The faculty code is not in the catalog"));
            }
        }
        if (!issues.isEmpty()) {
            return new Outcome(null, List.copyOf(issues));
        }
        return new Outcome(new VoterDetails(nationalId, firstName, lastName, birthDate,
                new ContactInfo(email.toLowerCase(Locale.ROOT), phone),
                new Residence(parishCode, mainStreet, secondaryStreet, houseNumber, reference), facultyCode),
                List.of());
    }

    private LocalDate birthDate(String raw, List<FieldIssue> issues) {
        String value = clean(raw);
        if (!required("birthDate", value, issues)) {
            return null;
        }
        LocalDate date = parseDate(value);
        if (date == null) {
            issues.add(new FieldIssue("birthDate", "INVALID_DATE", "Use the format yyyy-MM-dd or dd/MM/yyyy"));
            return null;
        }
        LocalDate today = LocalDate.now(clock);
        if (!date.isBefore(today)) {
            issues.add(new FieldIssue("birthDate", "INVALID_DATE", "The birth date must be in the past"));
            return null;
        }
        if (Period.between(date, today).getYears() < MINIMUM_VOTING_AGE) {
            issues.add(new FieldIssue("birthDate", "UNDERAGE_VOTER",
                    "Voters must be at least %d years old".formatted(MINIMUM_VOTING_AGE)));
            return null;
        }
        return date;
    }

    static LocalDate parseDate(String value) {
        for (DateTimeFormatter format : List.of(ISO, DAY_FIRST)) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // Try the next accepted format.
            }
        }
        return null;
    }

    private static String text(String field, String raw, int maxLength, boolean mandatory, List<FieldIssue> issues) {
        String value = clean(raw);
        if (value == null) {
            if (mandatory) {
                issues.add(new FieldIssue(field, "REQUIRED", "The field is required"));
            }
            return null;
        }
        if (value.length() > maxLength) {
            issues.add(new FieldIssue(field, "TOO_LONG", "At most %d characters".formatted(maxLength)));
            return null;
        }
        return value;
    }

    private static boolean required(String field, String value, List<FieldIssue> issues) {
        if (value == null) {
            issues.add(new FieldIssue(field, "REQUIRED", "The field is required"));
            return false;
        }
        return true;
    }

    private static String clean(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.strip().replaceAll("\\s+", " ");
        return value.isEmpty() ? null : value;
    }

    private boolean parishExists(String code) {
        return knownParishes.computeIfAbsent(code, catalog::parishExists);
    }

    private boolean facultyExists(String code) {
        return knownFaculties.computeIfAbsent(code, catalog::facultyExists);
    }
}
