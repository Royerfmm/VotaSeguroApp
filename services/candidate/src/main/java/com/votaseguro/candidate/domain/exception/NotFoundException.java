package com.votaseguro.candidate.domain.exception;

/**
 * Something the request refers to does not exist. The code is part of the API contract:
 * ELECTION_NOT_FOUND, POSITION_NOT_FOUND, CANDIDATE_LIST_NOT_FOUND or CANDIDATE_NOT_FOUND.
 */
public class NotFoundException extends RuntimeException {

    public static final String ELECTION_NOT_FOUND = "ELECTION_NOT_FOUND";
    public static final String POSITION_NOT_FOUND = "POSITION_NOT_FOUND";
    public static final String CANDIDATE_LIST_NOT_FOUND = "CANDIDATE_LIST_NOT_FOUND";
    public static final String CANDIDATE_NOT_FOUND = "CANDIDATE_NOT_FOUND";

    private final String code;

    public NotFoundException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
