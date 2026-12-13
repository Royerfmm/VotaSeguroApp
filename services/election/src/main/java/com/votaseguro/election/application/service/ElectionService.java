package com.votaseguro.election.application.service;

import com.votaseguro.election.application.port.in.AdvanceElectionStatusUseCase;
import com.votaseguro.election.application.port.in.ElectionFields;
import com.votaseguro.election.application.port.in.ManageElectionsUseCase;
import com.votaseguro.election.application.port.in.PageResult;
import com.votaseguro.election.application.port.in.QueryElectionsUseCase;
import com.votaseguro.election.application.port.out.ElectionRepositoryPort;
import com.votaseguro.election.application.port.out.FacultyCatalogPort;
import com.votaseguro.election.application.port.out.TransactionLogPort;
import com.votaseguro.election.domain.exception.DuplicateElectionCodeException;
import com.votaseguro.election.domain.exception.ElectionNotFoundException;
import com.votaseguro.election.domain.exception.ElectionRuleException;
import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionDetails;
import com.votaseguro.election.domain.model.ElectionPosition;
import com.votaseguro.election.domain.model.ElectionScope;
import com.votaseguro.election.domain.model.ElectionStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Creates, edits and moves elections through their life cycle, and opens and closes them on time.
 */
public class ElectionService implements ManageElectionsUseCase, QueryElectionsUseCase,
        AdvanceElectionStatusUseCase {

    static final int MAX_PAGE_SIZE = 100;
    static final String SYSTEM_USER = "system";
    static final int MAX_POSITIONS = 10;

    private final ElectionRepositoryPort elections;
    private final FacultyCatalogPort faculties;
    private final TransactionLogPort transactionLog;
    private final Clock clock;
    private final VotingDay votingDay;

    public ElectionService(ElectionRepositoryPort elections, FacultyCatalogPort faculties,
                           TransactionLogPort transactionLog, Clock clock, VotingDay votingDay) {
        this.elections = elections;
        this.faculties = faculties;
        this.transactionLog = transactionLog;
        this.clock = clock;
        this.votingDay = votingDay;
    }

    @Override
    public Election create(String code, ElectionFields fields, String transactionId, String requestedBy) {
        String normalizedCode = code.trim().toUpperCase(Locale.ROOT);
        if (elections.existsByCode(normalizedCode)) {
            transactionLog.record(transactionId, "ELECTION_CREATE", "REJECTED", normalizedCode, requestedBy);
            throw new DuplicateElectionCodeException(normalizedCode);
        }
        ElectionDetails details = validate(fields, List.of());
        Instant now = clock.instant();
        Election saved = elections.save(new Election(UUID.randomUUID(), normalizedCode, details.name(),
                details.description(), details.scope(), details.facultyCode(), details.votingDate(), details.startsAt(),
                details.endsAt(), ElectionStatus.DRAFT, details.positions(), now, now, null));
        transactionLog.record(transactionId, "ELECTION_CREATE", "SUCCESS", saved.id().toString(), requestedBy);
        return saved;
    }

    @Override
    public Election update(UUID id, ElectionFields fields, Long expectedVersion, String transactionId,
                           String requestedBy) {
        Election current = get(id);
        if (!current.status().isEditable()) {
            transactionLog.record(transactionId, "ELECTION_UPDATE", "REJECTED", id.toString(), requestedBy);
            throw new ElectionRuleException(ElectionRuleException.ELECTION_NOT_EDITABLE,
                    "Only DRAFT elections can be edited; this one is " + current.status());
        }
        ElectionDetails details = validate(fields, current.positions());
        // The client sends the version it read; a different one means someone else saved in between.
        Election base = expectedVersion == null ? current : current.withVersion(expectedVersion);
        Election toSave = base.withDetails(details, clock.instant());
        Election saved = elections.save(toSave);
        transactionLog.record(transactionId, "ELECTION_UPDATE", "SUCCESS", id.toString(), requestedBy);
        return saved;
    }

    @Override
    public Election changeStatus(UUID id, ElectionStatus next, String transactionId, String requestedBy) {
        Election current = get(id);
        // OPEN is reached only when the voting window starts; an administrator cannot open early.
        if (next == ElectionStatus.OPEN || !current.status().canMoveTo(next)) {
            transactionLog.record(transactionId, "ELECTION_" + next, "REJECTED", id.toString(), requestedBy);
            throw new ElectionRuleException(ElectionRuleException.INVALID_STATUS_TRANSITION,
                    "An election in status " + current.status() + " cannot move to " + next);
        }
        if (next == ElectionStatus.SCHEDULED) {
            // The dates may have become past while the election was a draft.
            validateWindow(current.startsAt(), current.endsAt());
        }
        Election saved = elections.save(current.withStatus(next, clock.instant()));
        transactionLog.record(transactionId, "ELECTION_" + next, "SUCCESS", id.toString(), requestedBy);
        return saved;
    }

    @Override
    public PageResult<Election> search(ElectionStatus status, String text, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String safeText = text == null || text.isBlank() ? null : text.trim();
        return elections.search(status, safeText, safePage, safeSize);
    }

    @Override
    public Election get(UUID id) {
        return elections.findById(id).orElseThrow(() -> new ElectionNotFoundException(id.toString()));
    }

    @Override
    public List<Election> current() {
        return elections.findByStatuses(EnumSet.of(ElectionStatus.SCHEDULED, ElectionStatus.OPEN));
    }

    @Override
    public int advance() {
        Instant now = clock.instant();
        int changed = 0;
        for (Election election : elections.findDue(ElectionStatus.SCHEDULED, true, now)) {
            changed += move(election, ElectionStatus.SCHEDULED, ElectionStatus.OPEN, now);
        }
        for (Election election : elections.findDue(ElectionStatus.OPEN, false, now)) {
            changed += move(election, ElectionStatus.OPEN, ElectionStatus.CLOSED, now);
        }
        return changed;
    }

    private int move(Election election, ElectionStatus expected, ElectionStatus next, Instant now) {
        String transactionId = "sys-" + UUID.randomUUID();
        if (!elections.compareAndSetStatus(election.id(), expected, next, now, transactionId)) {
            return 0;
        }
        transactionLog.record(transactionId, "ELECTION_" + next, "SUCCESS", election.id().toString(),
                SYSTEM_USER);
        return 1;
    }

    private ElectionDetails validate(ElectionFields fields, List<ElectionPosition> existing) {
        Objects.requireNonNull(fields, "fields");
        if (fields.votingDate() == null) {
            throw new ElectionRuleException(ElectionRuleException.INVALID_ELECTION_DATES,
                    "The voting date is required");
        }
        Instant startsAt = votingDay.start(fields.votingDate());
        Instant endsAt = votingDay.end(fields.votingDate());
        validateWindow(startsAt, endsAt);
        String facultyCode = null;
        if (fields.scope() == ElectionScope.FACULTY) {
            facultyCode = fields.facultyCode() == null ? null : fields.facultyCode().trim().toUpperCase(Locale.ROOT);
            if (facultyCode == null || facultyCode.isEmpty() || !faculties.facultyExists(facultyCode)) {
                throw new ElectionRuleException(ElectionRuleException.UNKNOWN_FACULTY,
                        "Faculty " + fields.facultyCode() + " does not exist");
            }
        }
        String description = fields.description() == null || fields.description().isBlank() ? null
                : fields.description().trim();
        return new ElectionDetails(fields.name().trim(), description, fields.scope(), facultyCode,
                fields.votingDate(), startsAt, endsAt, positions(fields.positions(), existing));
    }

    /**
     * Checks the authorities and numbers them in the order received. An existing position keeps its id when the
     * client sends it, or when the name is the same, so its candidates stay linked to it.
     */
    private static List<ElectionPosition> positions(List<ElectionFields.PositionField> requested,
                                                    List<ElectionPosition> existing) {
        if (requested == null || requested.isEmpty() || requested.size() > MAX_POSITIONS) {
            throw new ElectionRuleException(ElectionRuleException.INVALID_POSITIONS,
                    "An election elects between 1 and " + MAX_POSITIONS + " positions");
        }
        Set<String> names = new HashSet<>();
        List<ElectionPosition> result = new ArrayList<>();
        for (ElectionFields.PositionField field : requested) {
            String name = field == null || field.name() == null ? "" : field.name().trim();
            if (name.length() < 2 || name.length() > 80 || !names.add(name.toLowerCase(Locale.ROOT))) {
                throw new ElectionRuleException(ElectionRuleException.INVALID_POSITIONS,
                        "Each position needs a name of 2 to 80 characters, without repeating names");
            }
            UUID id = existing.stream()
                    .filter(p -> p.id().equals(field.id()) || p.name().equalsIgnoreCase(name))
                    .map(ElectionPosition::id)
                    .filter(candidate -> result.stream().noneMatch(r -> r.id().equals(candidate)))
                    .findFirst()
                    .orElseGet(UUID::randomUUID);
            result.add(new ElectionPosition(id, name, result.size() + 1));
        }
        return result;
    }

    /** The voting day must still be ahead: it cannot be scheduled once its opening time has passed. */
    private void validateWindow(Instant startsAt, Instant endsAt) {
        if (!startsAt.isAfter(clock.instant()) || !endsAt.isAfter(startsAt)) {
            throw new ElectionRuleException(ElectionRuleException.INVALID_ELECTION_DATES,
                    "The voting day must be in the future (it opens at " + votingDay.opensAt() + ")");
        }
    }
}
