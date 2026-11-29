package com.votaseguro.auth.adapter.in.web;

import static com.votaseguro.auth.adapter.in.web.ProblemResponses.problem;

import com.votaseguro.auth.adapter.in.web.ProblemResponses.ErrorCode;
import com.votaseguro.auth.domain.exception.AccountNotFoundException;
import com.votaseguro.auth.domain.exception.DuplicateAccountException;
import com.votaseguro.auth.domain.exception.InvalidCredentialsException;
import com.votaseguro.auth.domain.exception.InvalidCurrentPasswordException;
import com.votaseguro.auth.domain.exception.InvalidRoleAssignmentException;
import com.votaseguro.auth.domain.exception.SessionAlreadyActiveException;
import com.votaseguro.auth.domain.exception.SessionEndedException;
import com.votaseguro.auth.domain.exception.WeakPasswordException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps exceptions to RFC 9457 problem responses. Every response carries a stable "code"
 * that client apps translate into the user's language; "detail" is an English message for developers.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
        return problem(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS, "Authentication failed",
                ex.getMessage());
    }

    @ExceptionHandler(SessionAlreadyActiveException.class)
    public ProblemDetail handleSessionActive(SessionAlreadyActiveException ex) {
        return problem(HttpStatus.CONFLICT, ErrorCode.SESSION_ALREADY_ACTIVE, "Session already active",
                ex.getMessage());
    }

    @ExceptionHandler(SessionEndedException.class)
    public ProblemDetail handleSessionEnded(SessionEndedException ex) {
        return problem(HttpStatus.UNAUTHORIZED, ErrorCode.SESSION_ENDED, "Session ended", ex.getMessage());
    }

    @ExceptionHandler(WeakPasswordException.class)
    public ProblemDetail handleWeakPassword(WeakPasswordException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.WEAK_PASSWORD, "Weak password", ex.getMessage());
    }

    @ExceptionHandler(InvalidCurrentPasswordException.class)
    public ProblemDetail handleInvalidCurrentPassword(InvalidCurrentPasswordException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.INVALID_CURRENT_PASSWORD,
                "Invalid current password", ex.getMessage());
    }

    @ExceptionHandler(AccountNotFoundException.class)
    public ProblemDetail handleAccountNotFound(AccountNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ErrorCode.ACCOUNT_NOT_FOUND, "Account not found", ex.getMessage());
    }

    @ExceptionHandler(DuplicateAccountException.class)
    public ProblemDetail handleDuplicate(DuplicateAccountException ex) {
        return problem(HttpStatus.CONFLICT, ErrorCode.ACCOUNT_ALREADY_EXISTS, "Account already exists",
                ex.getMessage());
    }

    @ExceptionHandler(InvalidRoleAssignmentException.class)
    public ProblemDetail handleInvalidRoles(InvalidRoleAssignmentException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.INVALID_ROLE_ASSIGNMENT, "Invalid roles",
                ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, "Invalid request",
                "Request validation failed");
        problem.setProperty("errors", ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList());
        problem.setProperty("fields", ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField())
                .distinct()
                .toList());
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadable(HttpMessageNotReadableException ex) {
        return problem(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST, "Invalid request",
                "Request body is missing or malformed");
    }
}
