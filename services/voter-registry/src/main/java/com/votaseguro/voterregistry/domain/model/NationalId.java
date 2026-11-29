package com.votaseguro.voterregistry.domain.model;

import com.votaseguro.voterregistry.domain.exception.InvalidNationalIdException;

/**
 * Ecuadorian national identity number (cedula): 10 digits, a valid province code,
 * a third digit below 6 and a modulus 10 check digit.
 */
public record NationalId(String value) {

    private static final int[] COEFFICIENTS = {2, 1, 2, 1, 2, 1, 2, 1, 2};
    private static final int MAX_PROVINCE = 24;
    private static final int FOREIGN_RESIDENTS_PROVINCE = 30;

    public NationalId {
        if (!isValid(value)) {
            throw new InvalidNationalIdException(value);
        }
    }

    public static boolean isValid(String candidate) {
        if (candidate == null || !candidate.matches("\\d{10}")) {
            return false;
        }
        int province = Integer.parseInt(candidate.substring(0, 2));
        if ((province < 1 || province > MAX_PROVINCE) && province != FOREIGN_RESIDENTS_PROVINCE) {
            return false;
        }
        if (candidate.charAt(2) - '0' >= 6) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < COEFFICIENTS.length; i++) {
            int product = (candidate.charAt(i) - '0') * COEFFICIENTS[i];
            sum += product > 9 ? product - 9 : product;
        }
        int expectedCheckDigit = (10 - sum % 10) % 10;
        return expectedCheckDigit == candidate.charAt(9) - '0';
    }

    @Override
    public String toString() {
        return value;
    }
}
