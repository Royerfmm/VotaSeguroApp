package com.votaseguro.auth.adapter.in.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Builds RFC 9457 problem responses with the stable "code" property that client apps translate.
 */
public final class ProblemResponses {

    private ProblemResponses() {
    }

    public static ProblemDetail problem(HttpStatus status, ErrorCode code, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code.name());
        return problem;
    }

    /**
     * Stable error identifiers that are part of the API contract.
     */
    public enum ErrorCode {
        INVALID_CREDENTIALS,
        VALIDATION_FAILED,
        MALFORMED_REQUEST,
        SESSION_ALREADY_ACTIVE,
        SESSION_ENDED,
        PASSWORD_CHANGE_REQUIRED,
        WEAK_PASSWORD,
        INVALID_CURRENT_PASSWORD,
        ACCOUNT_NOT_FOUND,
        ACCOUNT_ALREADY_EXISTS,
        INVALID_ROLE_ASSIGNMENT,
        RATE_LIMITED
    }
}
