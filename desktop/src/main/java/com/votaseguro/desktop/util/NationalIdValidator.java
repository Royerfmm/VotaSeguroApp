package com.votaseguro.desktop.util;

/**
 * Local check of an Ecuadorian national id (cedula). Mirrors the server rule so the officer gets
 * immediate feedback; the server remains the authority.
 */
public final class NationalIdValidator {

    private static final int[] COEFFICIENTS = {2, 1, 2, 1, 2, 1, 2, 1, 2};

    private NationalIdValidator() {
    }

    public static boolean isValid(String candidate) {
        if (candidate == null || !candidate.matches("\\d{10}")) {
            return false;
        }
        int province = Integer.parseInt(candidate.substring(0, 2));
        if ((province < 1 || province > 24) && province != 30) {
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
        return (10 - sum % 10) % 10 == candidate.charAt(9) - '0';
    }
}
