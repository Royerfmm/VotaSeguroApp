package com.votaseguro.voterregistry.adapter.in.web.imports;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Columns of the import file. The template uses Spanish headers because administrators fill it in; the
 * English field names are accepted as well. Headers are compared without accents, case or spaces.
 */
public enum VoterFileColumns {

    NATIONAL_ID("cedula", "nationalId", true),
    FIRST_NAME("nombres", "firstName", true),
    LAST_NAME("apellidos", "lastName", true),
    BIRTH_DATE("fecha_nacimiento", "birthDate", true),
    EMAIL("correo", "email", true),
    PHONE("telefono", "phone", false),
    PARISH_CODE("codigo_parroquia", "parishCode", true),
    MAIN_STREET("calle_principal", "mainStreet", true),
    SECONDARY_STREET("calle_secundaria", "secondaryStreet", false),
    HOUSE_NUMBER("numero_casa", "houseNumber", false),
    ADDRESS_REFERENCE("referencia", "addressReference", false),
    FACULTY_CODE("codigo_facultad", "facultyCode", false);

    private final String header;
    private final String field;
    private final boolean required;

    VoterFileColumns(String header, String field, boolean required) {
        this.header = header;
        this.field = field;
        this.required = required;
    }

    /** Header written in the template. */
    public String header() {
        return header;
    }

    public boolean required() {
        return required;
    }

    static Optional<VoterFileColumns> fromHeader(String rawHeader) {
        String key = normalize(rawHeader).replace("_", "");
        for (VoterFileColumns column : values()) {
            if (column.header.replace("_", "").equals(key) || normalize(column.field).equals(key)) {
                return Optional.of(column);
            }
        }
        return Optional.empty();
    }

    /** Maps column positions in the header row to columns; unknown headers are ignored. */
    static Map<Integer, VoterFileColumns> resolve(List<String> headerRow) {
        Map<Integer, VoterFileColumns> positions = new LinkedHashMap<>();
        for (int i = 0; i < headerRow.size(); i++) {
            int position = i;
            fromHeader(headerRow.get(i)).ifPresent(column -> positions.putIfAbsent(position, column));
        }
        return positions;
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String noBom = value.replace("﻿", "");
        String noAccents = Normalizer.normalize(noBom, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.strip().toLowerCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
    }
}
