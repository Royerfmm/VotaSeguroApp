package com.votaseguro.candidate.domain.exception;

/**
 * A business rule was broken. The code is part of the API contract and the client apps translate it:
 * ELECTION_NOT_EDITABLE, CANDIDATE_NOT_REGISTERED_VOTER, CANDIDATE_VOTER_INACTIVE or BALLOT_NOT_PUBLISHED.
 */
public class CandidateRuleException extends RuntimeException {

    public static final String ELECTION_NOT_EDITABLE = "ELECTION_NOT_EDITABLE";
    public static final String CANDIDATE_NOT_REGISTERED_VOTER = "CANDIDATE_NOT_REGISTERED_VOTER";
    public static final String CANDIDATE_VOTER_INACTIVE = "CANDIDATE_VOTER_INACTIVE";
    public static final String BALLOT_NOT_PUBLISHED = "BALLOT_NOT_PUBLISHED";

    private final String code;

    public CandidateRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
