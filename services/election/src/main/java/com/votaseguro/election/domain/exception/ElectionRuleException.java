package com.votaseguro.election.domain.exception;

/**
 * A business rule was broken. The code is part of the API contract and the client apps translate it:
 * INVALID_ELECTION_DATES, ELECTION_NOT_EDITABLE, INVALID_STATUS_TRANSITION, UNKNOWN_FACULTY or INVALID_POSITIONS.
 */
public class ElectionRuleException extends RuntimeException {

    public static final String INVALID_ELECTION_DATES = "INVALID_ELECTION_DATES";
    public static final String ELECTION_NOT_EDITABLE = "ELECTION_NOT_EDITABLE";
    public static final String INVALID_STATUS_TRANSITION = "INVALID_STATUS_TRANSITION";
    public static final String UNKNOWN_FACULTY = "UNKNOWN_FACULTY";
    public static final String INVALID_POSITIONS = "INVALID_POSITIONS";

    private final String code;

    public ElectionRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
