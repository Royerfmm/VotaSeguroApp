package com.votaseguro.voterregistry.application.service;

import com.votaseguro.voterregistry.application.port.in.ImportVotersUseCase;
import com.votaseguro.voterregistry.application.port.out.DistrictCatalogPort;
import com.votaseguro.voterregistry.application.port.out.TransactionLogPort;
import com.votaseguro.voterregistry.application.port.out.VoterImportRepositoryPort;
import com.votaseguro.voterregistry.application.port.out.VoterRepositoryPort;
import com.votaseguro.voterregistry.domain.exception.ImportNotFoundException;
import com.votaseguro.voterregistry.domain.exception.InvalidImportFileException;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.FieldIssue;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.domain.model.VoterDetails;
import com.votaseguro.voterregistry.domain.model.VoterImport;
import com.votaseguro.voterregistry.domain.model.VoterImport.AccountProgress;
import com.votaseguro.voterregistry.domain.model.VoterImport.RowIssue;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Bulk import of voters. Each row is validated with the same rules as the web form; duplicates inside the file
 * and voters already registered are rejected row by row, and the valid rows are saved together.
 */
public class VoterImportService implements ImportVotersUseCase {

    private final VoterRepositoryPort voters;
    private final VoterImportRepositoryPort imports;
    private final DistrictCatalogPort catalog;
    private final AccountProvisioner provisioner;
    private final TransactionLogPort transactionLog;
    private final Clock clock;
    private final int maxRows;

    public VoterImportService(VoterRepositoryPort voters, VoterImportRepositoryPort imports,
                              DistrictCatalogPort catalog, AccountProvisioner provisioner,
                              TransactionLogPort transactionLog, Clock clock, int maxRows) {
        this.voters = voters;
        this.imports = imports;
        this.catalog = catalog;
        this.provisioner = provisioner;
        this.transactionLog = transactionLog;
        this.clock = clock;
        this.maxRows = maxRows;
    }

    @Override
    public VoterImport importVoters(ImportCommand command, String transactionId, String requestedBy) {
        List<ImportRow> rows = command.rows();
        if (rows.isEmpty()) {
            throw new InvalidImportFileException("IMPORT_FILE_INVALID", "The file has no data rows");
        }
        if (rows.size() > maxRows) {
            throw new InvalidImportFileException("IMPORT_TOO_LARGE",
                    "The file has %d rows; the limit is %d".formatted(rows.size(), maxRows));
        }
        Set<String> alreadyRegistered = voters.findExistingNationalIds(rows.stream()
                .map(row -> row.fields().nationalId())
                .filter(Objects::nonNull)
                .map(String::strip)
                .toList());
        VoterValidator validator = new VoterValidator(catalog, clock);
        Set<String> seen = new HashSet<>();
        List<RowIssue> errors = new ArrayList<>();
        List<VoterDetails> valid = new ArrayList<>();
        for (ImportRow row : rows) {
            VoterValidator.Outcome outcome = validator.validate(row.fields());
            List<FieldIssue> issues = new ArrayList<>(outcome.issues());
            if (outcome.valid()) {
                String id = outcome.details().nationalId().value();
                if (alreadyRegistered.contains(id)) {
                    issues.add(new FieldIssue("nationalId", "DUPLICATE_VOTER", "The voter is already registered"));
                } else if (!seen.add(id)) {
                    issues.add(new FieldIssue("nationalId", "DUPLICATE_IN_FILE",
                            "The national id appears more than once in the file"));
                }
            }
            if (issues.isEmpty()) {
                valid.add(outcome.details());
            } else {
                issues.forEach(issue -> errors.add(
                        new RowIssue(row.line(), issue.field(), issue.code(), issue.message())));
            }
        }
        int rejected = rows.size() - valid.size();
        Instant now = clock.instant();
        if (command.dryRun()) {
            return new VoterImport(null, command.fileName(), true, rows.size(), valid.size(), rejected, errors,
                    AccountProgress.NONE, requestedBy, now);
        }
        UUID importId = UUID.randomUUID();
        List<Voter> newVoters = valid.stream()
                .map(details -> new Voter(UUID.randomUUID(), details.nationalId(), details.firstName(),
                        details.lastName(), details.birthDate(), details.contact(), details.residence(),
                        details.facultyCode(), null, null, true, AccountStatus.PENDING, importId, now, now))
                .toList();
        VoterImport saved = imports.saveWithVoters(new VoterImport(importId, command.fileName(), false,
                rows.size(), valid.size(), rejected, errors, AccountProgress.NONE, requestedBy, now), newVoters);
        transactionLog.record(transactionId, "VOTER_IMPORT", "SUCCESS",
                "%s imported=%d rejected=%d".formatted(importId, valid.size(), rejected), requestedBy);
        List<NationalId> ids = newVoters.stream().map(Voter::nationalId).toList();
        provisioner.provisionLater(ids, transactionId);
        return saved.withAccounts(new AccountProgress(ids.size(), 0, 0));
    }

    @Override
    public VoterImport getImport(UUID importId) {
        VoterImport voterImport = imports.findById(importId).orElseThrow(ImportNotFoundException::new);
        return voterImport.withAccounts(voters.countAccountsByImport(importId));
    }
}
