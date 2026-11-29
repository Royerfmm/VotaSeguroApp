package com.votaseguro.votingdistrict.adapter.in.web;

import com.votaseguro.votingdistrict.domain.CatalogEntryNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps domain exceptions to RFC 9457 problem responses with a stable "code" that client apps translate.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(CatalogEntryNotFoundException.class)
    public ProblemDetail handleNotFound(CatalogEntryNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Catalog entry not found");
        problem.setProperty("code", "CATALOG_ENTRY_NOT_FOUND");
        problem.setProperty("entryType", ex.entryType().toUpperCase());
        return problem;
    }
}
