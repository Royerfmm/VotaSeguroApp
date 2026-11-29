package com.votaseguro.voterregistry.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Result of a bulk import.
 *
 * @param id       null for a dry run, which is not stored
 * @param accounts progress of the login accounts of the imported voters; empty for a dry run
 */
public record VoterImport(
        UUID id,
        String fileName,
        boolean dryRun,
        int totalRows,
        int importedRows,
        int rejectedRows,
        List<RowIssue> errors,
        AccountProgress accounts,
        String createdBy,
        Instant createdAt) {

    public VoterImport {
        errors = List.copyOf(errors);
    }

    public VoterImport withAccounts(AccountProgress progress) {
        return new VoterImport(id, fileName, dryRun, totalRows, importedRows, rejectedRows, errors, progress,
                createdBy, createdAt);
    }

    /** A problem in one row of the file. */
    public record RowIssue(int line, String field, String code, String message) {
    }

    public record AccountProgress(long pending, long created, long failed) {

        public static final AccountProgress NONE = new AccountProgress(0, 0, 0);
    }
}
