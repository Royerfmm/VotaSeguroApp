package com.votaseguro.candidate.domain.exception;

/**
 * The value must be unique inside the election. The code is part of the API contract:
 * DUPLICATE_LIST_NAME, DUPLICATE_BALLOT_NUMBER, DUPLICATE_CANDIDATE or POSITION_TAKEN.
 */
public class DuplicateException extends RuntimeException {

    public static final String DUPLICATE_LIST_NAME = "DUPLICATE_LIST_NAME";
    public static final String DUPLICATE_BALLOT_NUMBER = "DUPLICATE_BALLOT_NUMBER";
    public static final String DUPLICATE_CANDIDATE = "DUPLICATE_CANDIDATE";
    public static final String POSITION_TAKEN = "POSITION_TAKEN";

    private final String code;

    public DuplicateException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
