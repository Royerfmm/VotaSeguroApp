package com.votaseguro.election.adapter.in.web;

import com.votaseguro.election.domain.exception.DuplicateElectionCodeException;
import com.votaseguro.election.domain.exception.ElectionNotFoundException;
import com.votaseguro.election.domain.exception.ElectionRuleException;
import com.votaseguro.election.domain.exception.ExternalServiceUnavailableException;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Maps domain exceptions to RFC 9457 problem responses. Every response carries a stable "code"
 * that client apps translate into the user's language; "detail" is an English message for developers.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ElectionNotFoundException.class)
    public ProblemDetail handleNotFound(ElectionNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ErrorCode.ELECTION_NOT_FOUND.name(), "Election not found",
                ex.getMessage());
    }

    @ExceptionHandler({DuplicateElectionCodeException.class, DataIntegrityViolationException.class})
    public ProblemDetail handleDuplicate(RuntimeException ex) {
        return problem(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_ELECTION_CODE.name(), "Duplicate election",
                ex instanceof DuplicateElectionCodeException ? ex.getMessage()
                        : "An election with the same code already exists");
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ProblemDetail handleConcurrentChange(ObjectOptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, ErrorCode.ELECTION_MODIFIED.name(), "Election modified",
                "Someone else changed this election; reload it and try again");
    }

    @ExceptionHandler(ElectionRuleException.class)
    public ProblemDetail handleRule(ElectionRuleException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, ex.code(), "Business rule violated", ex.getMessage());
    }

    @ExceptionHandler(ExternalServiceUnavailableException.class)
    public ProblemDetail handleUnavailable(ExternalServiceUnavailableException ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.CATALOG_SERVICE_UNAVAILABLE.name(),
                "Service unavailable", ex.service() + " is not available right now; try again in a moment");
    }

    @ExceptionHandler(ElectionController.MissingCodeException.class)
    public ProblemDetail handleMissingCode(ElectionController.MissingCodeException ex) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED.name(),
                "Invalid request", "Request validation failed");
        problem.setProperty("errors", List.of(ex.getMessage()));
        problem.setProperty("fields", List.of("code"));
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED.name(),
                "Invalid request", "Request validation failed");
        problem.setProperty("errors", ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList());
        problem.setProperty("fields", ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField())
                .distinct()
                .toList());
        return problem;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ProblemDetail handleUnreadable(Exception ex) {
        return problem(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST.name(), "Invalid request",
                "Request is missing or malformed");
    }

    private static ProblemDetail problem(HttpStatus status, String code, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code);
        return problem;
    }

    /**
     * Stable error identifiers that are part of the API contract. Business rule codes (INVALID_ELECTION_DATES,
     * ELECTION_NOT_EDITABLE, INVALID_STATUS_TRANSITION, UNKNOWN_FACULTY) are listed in ElectionRuleException.
     */
    enum ErrorCode {
        VALIDATION_FAILED,
        MALFORMED_REQUEST,
        ELECTION_NOT_FOUND,
        DUPLICATE_ELECTION_CODE,
        ELECTION_MODIFIED,
        CATALOG_SERVICE_UNAVAILABLE
    }
}
