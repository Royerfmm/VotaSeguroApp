package com.votaseguro.voterregistry.adapter.in.web.dto;

import com.votaseguro.voterregistry.domain.model.VoterImport;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VoterImportResponse(
        UUID id,
        String fileName,
        boolean dryRun,
        int totalRows,
        int importedRows,
        int rejectedRows,
        List<RowError> errors,
        Accounts accounts,
        String createdBy,
        Instant createdAt) {

    public static VoterImportResponse from(VoterImport result) {
        return new VoterImportResponse(result.id(), result.fileName(), result.dryRun(), result.totalRows(),
                result.importedRows(), result.rejectedRows(),
                result.errors().stream()
                        .map(error -> new RowError(error.line(), error.field(), error.code(), error.message()))
                        .toList(),
                new Accounts(result.accounts().pending(), result.accounts().created(), result.accounts().failed()),
                result.createdBy(), result.createdAt());
    }

    public record RowError(int line, String field, String code, String message) {
    }

    public record Accounts(long pending, long created, long failed) {
    }
}
