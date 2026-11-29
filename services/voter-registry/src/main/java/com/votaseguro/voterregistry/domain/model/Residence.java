package com.votaseguro.voterregistry.domain.model;

/**
 * Home address. The parish code comes from the voting district catalog (INEC, six digits) and identifies the
 * canton and province as well. It is used to find the nearest polling place.
 */
public record Residence(String parishCode, String mainStreet, String secondaryStreet, String houseNumber,
                        String reference) {

    public static final Residence EMPTY = new Residence(null, null, null, null, null);

    /**
     * One-line address in the usual Ecuadorian form, for example "Av. 10 de Agosto N24-15 y Colon".
     */
    public String summary() {
        StringBuilder line = new StringBuilder();
        append(line, mainStreet, "");
        append(line, houseNumber, " ");
        append(line, secondaryStreet, " y ");
        return line.isEmpty() ? null : line.toString();
    }

    private static void append(StringBuilder line, String value, String separator) {
        if (value != null && !value.isBlank()) {
            line.append(line.isEmpty() ? "" : separator).append(value.trim());
        }
    }
}
