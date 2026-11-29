package com.votaseguro.voterregistry.application.port.in;

import com.votaseguro.voterregistry.domain.model.VoterImport;
import java.util.List;
import java.util.UUID;

/**
 * Bulk registration from a CSV, TXT or XLSX file.
 */
public interface ImportVotersUseCase {

    /**
     * Validates every row and registers the valid ones. Rows with errors are skipped and reported. With
     * {@code dryRun} nothing is saved, so the administrator can fix the file first. Login accounts of the
     * imported voters are created in the background.
     */
    VoterImport importVoters(ImportCommand command, String transactionId, String requestedBy);

    VoterImport getImport(UUID importId);

    record ImportCommand(String fileName, List<ImportRow> rows, boolean dryRun) {
    }

    /** @param line line number in the file, header included, so the administrator can find the row */
    record ImportRow(int line, VoterFields fields) {
    }
}
