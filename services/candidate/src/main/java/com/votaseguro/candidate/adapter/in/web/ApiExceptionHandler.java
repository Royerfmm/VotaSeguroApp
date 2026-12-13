package com.votaseguro.candidate.adapter.in.web;

import com.votaseguro.candidate.domain.exception.CandidateRuleException;
import com.votaseguro.candidate.domain.exception.DuplicateException;
import com.votaseguro.candidate.domain.exception.ExternalServiceUnavailableException;
import com.votaseguro.candidate.domain.exception.InvalidNationalIdException;
import com.votaseguro.candidate.domain.exception.NotFoundException;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Maps domain exceptions to RFC 9457 problem responses. Every response carries a stable "code"
 * that client apps translate into the user's language; "detail" is an English message for developers.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail handleNotFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ex.code(), "Not found", ex.getMessage());
    }

    @ExceptionHandler(DuplicateException.class)
    public ProblemDetail handleDuplicate(DuplicateException ex) {
        return problem(HttpStatus.CONFLICT, ex.code(), "Duplicate value", ex.getMessage());
    }

    /** Two requests at the same time passed the checks; the database unique keys stopped the second one. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleIntegrity(DataIntegrityViolationException ex) {
        return problem(HttpStatus.CONFLICT, ErrorCode.CONCURRENT_CHANGE.name(), "Duplicate value",
                "Someone else saved the same value at the same time; reload and try again");
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ProblemDetail handleConcurrentChange(ObjectOptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, ErrorCode.CONCURRENT_CHANGE.name(), "Modified by someone else",
                "Someone else changed this record; reload it and try again");
    }

    @ExceptionHandler(CandidateRuleException.class)
    public ProblemDetail handleRule(CandidateRuleException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, ex.code(), "Business rule violated", ex.getMessage());
    }

    @ExceptionHandler(InvalidNationalIdException.class)
    public ProblemDetail handleInvalidNationalId(InvalidNationalIdException ex) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.INVALID_NATIONAL_ID.name(),
                "Business rule violated", ex.getMessage());
        problem.setProperty("fields", List.of("nationalId"));
        return problem;
    }

    @ExceptionHandler(ExternalServiceUnavailableException.class)
    public ProblemDetail handleUnavailable(ExternalServiceUnavailableException ex) {
        ErrorCode code = "election".equals(ex.service()) ? ErrorCode.ELECTION_SERVICE_UNAVAILABLE
                : ErrorCode.VOTER_REGISTRY_UNAVAILABLE;
        return problem(HttpStatus.SERVICE_UNAVAILABLE, code.name(), "Service unavailable",
                ex.service() + " is not available right now; try again in a moment");
    }

    @ExceptionHandler(CandidateListController.MissingFieldException.class)
    public ProblemDetail handleMissingField(CandidateListController.MissingFieldException ex) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED.name(),
                "Invalid request", "Request validation failed");
        problem.setProperty("errors", List.of(ex.getMessage()));
        problem.setProperty("fields", List.of(ex.field()));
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

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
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
     * Stable error identifiers that are part of the API contract. The codes of not found, duplicate and business
     * rule errors are listed in NotFoundException, DuplicateException and CandidateRuleException.
     */
    enum ErrorCode {
        VALIDATION_FAILED,
        MALFORMED_REQUEST,
        INVALID_NATIONAL_ID,
        CONCURRENT_CHANGE,
        ELECTION_SERVICE_UNAVAILABLE,
        VOTER_REGISTRY_UNAVAILABLE
    }
}
