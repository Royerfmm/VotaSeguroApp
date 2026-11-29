package com.votaseguro.voterregistry.adapter.in.web;

import com.votaseguro.voterregistry.domain.exception.DuplicateVoterException;
import com.votaseguro.voterregistry.domain.exception.ExternalServiceUnavailableException;
import com.votaseguro.voterregistry.domain.exception.ImportNotFoundException;
import com.votaseguro.voterregistry.domain.exception.InvalidImportFileException;
import com.votaseguro.voterregistry.domain.exception.InvalidNationalIdException;
import com.votaseguro.voterregistry.domain.exception.PollingPlaceNotFoundException;
import com.votaseguro.voterregistry.domain.exception.VoterNotFoundException;
import com.votaseguro.voterregistry.domain.exception.VoterValidationException;
import com.votaseguro.voterregistry.domain.model.FieldIssue;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

/**
 * Maps domain exceptions to RFC 9457 problem responses. Every response carries a stable "code"
 * that client apps translate into the user's language; "detail" is an English message for developers.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(VoterNotFoundException.class)
    public ProblemDetail handleNotFound(VoterNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ErrorCode.VOTER_NOT_FOUND, "Voter not found", ex.getMessage());
    }

    @ExceptionHandler(ImportNotFoundException.class)
    public ProblemDetail handleImportNotFound(ImportNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ErrorCode.IMPORT_NOT_FOUND, "Import not found", ex.getMessage());
    }

    @ExceptionHandler(DuplicateVoterException.class)
    public ProblemDetail handleDuplicate(DuplicateVoterException ex) {
        return problem(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_VOTER, "Duplicate voter", ex.getMessage());
    }

    @ExceptionHandler(InvalidNationalIdException.class)
    public ProblemDetail handleInvalidNationalId(InvalidNationalIdException ex) {
        return businessRule(ErrorCode.INVALID_NATIONAL_ID.name(), ex);
    }

    /**
     * The code is the first issue found (for example INVALID_NATIONAL_ID or UNKNOWN_PARISH), so simple clients
     * show one message; "issues" lists every field with its own code.
     */
    @ExceptionHandler(VoterValidationException.class)
    public ProblemDetail handleVoterValidation(VoterValidationException ex) {
        FieldIssue first = ex.issues().getFirst();
        ProblemDetail problem = businessRule(first.code(), ex);
        problem.setProperty("issues", ex.issues());
        problem.setProperty("fields", ex.issues().stream().map(FieldIssue::field).distinct().toList());
        return problem;
    }

    @ExceptionHandler(PollingPlaceNotFoundException.class)
    public ProblemDetail handlePollingPlaceNotFound(PollingPlaceNotFoundException ex) {
        return businessRule(ErrorCode.POLLING_PLACE_NOT_FOUND.name(), ex);
    }

    @ExceptionHandler(InvalidImportFileException.class)
    public ProblemDetail handleInvalidFile(InvalidImportFileException ex) {
        HttpStatus status = switch (ex.code()) {
            case "UNSUPPORTED_FILE_TYPE" -> HttpStatus.UNSUPPORTED_MEDIA_TYPE;
            case "IMPORT_TOO_LARGE" -> HttpStatus.CONTENT_TOO_LARGE;
            default -> HttpStatus.UNPROCESSABLE_CONTENT;
        };
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
        problem.setTitle("Invalid import file");
        problem.setProperty("code", ex.code());
        if (!ex.missingColumns().isEmpty()) {
            problem.setProperty("missingColumns", ex.missingColumns());
        }
        return problem;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleTooLarge(MaxUploadSizeExceededException ex) {
        return problem(HttpStatus.CONTENT_TOO_LARGE, ErrorCode.IMPORT_TOO_LARGE, "Invalid import file",
                "The file is larger than 5 MB");
    }

    @ExceptionHandler(MultipartException.class)
    public ProblemDetail handleMultipart(MultipartException ex) {
        return problem(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST, "Invalid request",
                "Send the file in the multipart part named \"file\"");
    }

    @ExceptionHandler(ExternalServiceUnavailableException.class)
    public ProblemDetail handleUnavailable(ExternalServiceUnavailableException ex) {
        ErrorCode code = "auth".equals(ex.service()) ? ErrorCode.ACCOUNT_SERVICE_UNAVAILABLE
                : ErrorCode.CATALOG_SERVICE_UNAVAILABLE;
        return problem(HttpStatus.SERVICE_UNAVAILABLE, code, "Service unavailable",
                ex.service() + " is not available right now; try again in a moment");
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

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ProblemDetail handleUnreadable(Exception ex) {
        return problem(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST, "Invalid request",
                "Request is missing or malformed");
    }

    private static ProblemDetail businessRule(String code, RuntimeException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
        problem.setTitle("Business rule violated");
        problem.setProperty("code", code);
        return problem;
    }

    private static ProblemDetail problem(HttpStatus status, ErrorCode code, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code.name());
        return problem;
    }

    /**
     * Stable error identifiers that are part of the API contract. Field-level codes of voter validation
     * (UNDERAGE_VOTER, UNKNOWN_PARISH...) are listed in FieldIssue.
     */
    enum ErrorCode {
        VALIDATION_FAILED,
        MALFORMED_REQUEST,
        VOTER_NOT_FOUND,
        DUPLICATE_VOTER,
        INVALID_NATIONAL_ID,
        POLLING_PLACE_NOT_FOUND,
        IMPORT_NOT_FOUND,
        IMPORT_TOO_LARGE,
        ACCOUNT_SERVICE_UNAVAILABLE,
        CATALOG_SERVICE_UNAVAILABLE
    }
}
