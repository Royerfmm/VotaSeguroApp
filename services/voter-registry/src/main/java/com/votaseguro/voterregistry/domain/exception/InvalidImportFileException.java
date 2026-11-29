package com.votaseguro.voterregistry.domain.exception;

import java.util.List;

/**
 * The uploaded file cannot be imported: unsupported type, unreadable content, missing columns or too many rows.
 */
public class InvalidImportFileException extends RuntimeException {

    private final String code;
    private final List<String> missingColumns;

    public InvalidImportFileException(String code, String message) {
        this(code, message, List.of());
    }

    public InvalidImportFileException(String code, String message, List<String> missingColumns) {
        super(message);
        this.code = code;
        this.missingColumns = List.copyOf(missingColumns);
    }

    /** IMPORT_FILE_INVALID, UNSUPPORTED_FILE_TYPE or IMPORT_TOO_LARGE. */
    public String code() {
        return code;
    }

    public List<String> missingColumns() {
        return missingColumns;
    }
}
