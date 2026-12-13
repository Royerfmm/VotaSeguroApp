package com.votaseguro.candidate.application.service;

import com.votaseguro.candidate.application.port.in.ManageCandidateListsUseCase;
import com.votaseguro.candidate.application.port.in.ManageCandidatesUseCase;
import com.votaseguro.candidate.application.port.in.ReadBallotUseCase;
import com.votaseguro.candidate.application.port.out.CandidateListRepositoryPort;
import com.votaseguro.candidate.application.port.out.CandidateRepositoryPort;
import com.votaseguro.candidate.application.port.out.ElectionPort;
import com.votaseguro.candidate.application.port.out.TransactionLogPort;
import com.votaseguro.candidate.application.port.out.VoterRegistryPort;
import com.votaseguro.candidate.domain.exception.CandidateRuleException;
import com.votaseguro.candidate.domain.exception.DuplicateException;
import com.votaseguro.candidate.domain.exception.NotFoundException;
import com.votaseguro.candidate.domain.model.Ballot;
import com.votaseguro.candidate.domain.model.Candidate;
import com.votaseguro.candidate.domain.model.CandidateList;
import com.votaseguro.candidate.domain.model.ElectionSnapshot;
import com.votaseguro.candidate.domain.model.NationalId;
import com.votaseguro.candidate.domain.model.RegisteredVoter;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lists, candidates and the ballot. Every change first asks the election service whether the election is still a
 * DRAFT; adding a candidate also asks the voter registry whether the person is an active voter.
 */
public class CandidateService implements ManageCandidateListsUseCase, ManageCandidatesUseCase, ReadBallotUseCase {

    static final String DEFAULT_COLOR = "#1F4E79";

    private final CandidateListRepositoryPort lists;
    private final CandidateRepositoryPort candidates;
    private final ElectionPort elections;
    private final VoterRegistryPort voterRegistry;
    private final TransactionLogPort transactionLog;
    private final Clock clock;

    public CandidateService(CandidateListRepositoryPort lists, CandidateRepositoryPort candidates,
                            ElectionPort elections, VoterRegistryPort voterRegistry, TransactionLogPort transactionLog,
                            Clock clock) {
        this.lists = lists;
        this.candidates = candidates;
        this.elections = elections;
        this.voterRegistry = voterRegistry;
        this.transactionLog = transactionLog;
        this.clock = clock;
    }

    // ---- Lists ----

    @Override
    public CandidateList create(UUID electionId, ListFields fields, String transactionId, String requestedBy) {
        requireEditable(electionId, "LIST_CREATE", transactionId, requestedBy);
        ListFields clean = clean(fields);
        checkUnique(electionId, null, clean);
        Instant now = clock.instant();
        CandidateList saved = lists.save(new CandidateList(UUID.randomUUID(), electionId, clean.name(),
                clean.acronym(), clean.ballotNumber(), clean.color(), now, now, null));
        transactionLog.record(transactionId, "LIST_CREATE", "SUCCESS", saved.id().toString(), requestedBy);
        return saved;
    }

    @Override
    public CandidateList update(UUID listId, ListFields fields, Long expectedVersion, String transactionId,
                                String requestedBy) {
        CandidateList current = get(listId);
        requireEditable(current.electionId(), "LIST_UPDATE", transactionId, requestedBy);
        ListFields clean = clean(fields);
        checkUnique(current.electionId(), listId, clean);
        CandidateList saved = lists.save(current.withDetails(clean.name(), clean.acronym(), clean.ballotNumber(),
                clean.color(), expectedVersion, clock.instant()));
        transactionLog.record(transactionId, "LIST_UPDATE", "SUCCESS", listId.toString(), requestedBy);
        return saved;
    }

    @Override
    public void delete(UUID listId, String transactionId, String requestedBy) {
        CandidateList current = get(listId);
        requireEditable(current.electionId(), "LIST_DELETE", transactionId, requestedBy);
        candidates.deleteByList(listId);
        lists.delete(listId);
        transactionLog.record(transactionId, "LIST_DELETE", "SUCCESS", listId.toString(), requestedBy);
    }

    @Override
    public List<CandidateList> findByElection(UUID electionId) {
        return lists.findByElection(electionId).stream()
                .sorted(Comparator.comparingInt(CandidateList::ballotNumber)).toList();
    }

    @Override
    public CandidateList get(UUID listId) {
        return lists.findById(listId).orElseThrow(() -> new NotFoundException(
                NotFoundException.CANDIDATE_LIST_NOT_FOUND, "List " + listId + " does not exist"));
    }

    // ---- Candidates ----

    @Override
    public Candidate add(UUID listId, String nationalId, UUID positionId, String transactionId,
                         String requestedBy) {
        CandidateList list = get(listId);
        NationalId id = new NationalId(nationalId);
        ElectionSnapshot election = requireEditable(list.electionId(), "CANDIDATE_ADD", transactionId, requestedBy);
        ElectionSnapshot.Position position = requirePosition(election, positionId);
        checkPositionFree(listId, null, position);
        if (candidates.existsInElection(list.electionId(), id.value())) {
            reject("CANDIDATE_ADD", id.value(), transactionId, requestedBy);
            throw new DuplicateException(DuplicateException.DUPLICATE_CANDIDATE,
                    "This person is already a candidate in this election");
        }
        RegisteredVoter voter = voterRegistry.findVoter(id.value()).orElseThrow(() -> {
            reject("CANDIDATE_ADD", id.value(), transactionId, requestedBy);
            return new CandidateRuleException(CandidateRuleException.CANDIDATE_NOT_REGISTERED_VOTER,
                    "The candidate must be a registered voter");
        });
        if (!voter.active()) {
            reject("CANDIDATE_ADD", id.value(), transactionId, requestedBy);
            throw new CandidateRuleException(CandidateRuleException.CANDIDATE_VOTER_INACTIVE,
                    "The candidate is not an active voter");
        }
        Instant now = clock.instant();
        Candidate saved = candidates.save(new Candidate(UUID.randomUUID(), listId, list.electionId(), position.id(),
                position.name(), id.value(), voter.firstName(), voter.lastName(), now, now, null));
        transactionLog.record(transactionId, "CANDIDATE_ADD", "SUCCESS", saved.id().toString(), requestedBy);
        return saved;
    }

    @Override
    public Candidate changePosition(UUID candidateId, UUID positionId, Long expectedVersion, String transactionId,
                                    String requestedBy) {
        Candidate current = requireCandidate(candidateId);
        ElectionSnapshot election = requireEditable(current.electionId(), "CANDIDATE_UPDATE", transactionId,
                requestedBy);
        ElectionSnapshot.Position position = requirePosition(election, positionId);
        checkPositionFree(current.listId(), candidateId, position);
        Candidate saved = candidates.save(current.withPosition(position.id(), position.name(), expectedVersion,
                clock.instant()));
        transactionLog.record(transactionId, "CANDIDATE_UPDATE", "SUCCESS", candidateId.toString(), requestedBy);
        return saved;
    }

    @Override
    public void remove(UUID candidateId, String transactionId, String requestedBy) {
        Candidate current = requireCandidate(candidateId);
        requireEditable(current.electionId(), "CANDIDATE_REMOVE", transactionId, requestedBy);
        candidates.deleteCandidate(candidateId);
        transactionLog.record(transactionId, "CANDIDATE_REMOVE", "SUCCESS", candidateId.toString(), requestedBy);
    }

    @Override
    public List<Candidate> findByList(UUID listId) {
        get(listId);
        return candidates.findByList(listId).stream()
                .sorted(Comparator.comparing(Candidate::positionName)).toList();
    }

    // ---- Ballot ----

    /**
     * Builds the ballot by position. A candidate whose position was removed from the election afterwards is left
     * out, so the ballot always matches the election's authorities.
     */
    @Override
    public Ballot ballot(UUID electionId, boolean preview) {
        ElectionSnapshot election = requireElection(electionId);
        if (!preview && !election.isPublished()) {
            throw new CandidateRuleException(CandidateRuleException.BALLOT_NOT_PUBLISHED,
                    "The ballot is published when the election is scheduled");
        }
        Map<UUID, CandidateList> listsById = lists.findByElection(electionId).stream()
                .collect(Collectors.toMap(CandidateList::id, Function.identity()));
        Map<UUID, List<Candidate>> byPosition = candidates.findCandidatesByElection(electionId).stream()
                .filter(candidate -> listsById.containsKey(candidate.listId()))
                .collect(Collectors.groupingBy(Candidate::positionId));
        List<Ballot.Section> sections = election.positions().stream()
                .sorted(Comparator.comparingInt(ElectionSnapshot.Position::displayOrder))
                .map(position -> new Ballot.Section(position, byPosition.getOrDefault(position.id(), List.of())
                        .stream()
                        .map(candidate -> new Ballot.Option(candidate, listsById.get(candidate.listId())))
                        .sorted(Comparator.comparingInt(option -> option.list().ballotNumber()))
                        .toList()))
                .toList();
        return new Ballot(election, sections);
    }

    // ---- Rules ----

    private ElectionSnapshot requireElection(UUID electionId) {
        return elections.findElection(electionId).orElseThrow(() -> new NotFoundException(
                NotFoundException.ELECTION_NOT_FOUND, "Election " + electionId + " does not exist"));
    }

    private ElectionSnapshot requireEditable(UUID electionId, String operation, String transactionId,
                                             String requestedBy) {
        ElectionSnapshot election = requireElection(electionId);
        if (!election.isEditable()) {
            reject(operation, electionId.toString(), transactionId, requestedBy);
            throw new CandidateRuleException(CandidateRuleException.ELECTION_NOT_EDITABLE,
                    "Lists and candidates change only while the election is a DRAFT; it is " + election.status());
        }
        return election;
    }

    private static ElectionSnapshot.Position requirePosition(ElectionSnapshot election, UUID positionId) {
        return election.position(positionId).orElseThrow(() -> new NotFoundException(
                NotFoundException.POSITION_NOT_FOUND, "The election does not elect position " + positionId));
    }

    private void checkPositionFree(UUID listId, UUID ownId, ElectionSnapshot.Position position) {
        boolean taken = candidates.findByList(listId).stream()
                .anyMatch(c -> c.positionId().equals(position.id()) && !c.id().equals(ownId));
        if (taken) {
            throw new DuplicateException(DuplicateException.POSITION_TAKEN,
                    "This list already has a candidate for " + position.name());
        }
    }

    private void reject(String operation, String subject, String transactionId, String requestedBy) {
        transactionLog.record(transactionId, operation, "REJECTED", subject, requestedBy);
    }

    private Candidate requireCandidate(UUID candidateId) {
        return candidates.findCandidate(candidateId).orElseThrow(() -> new NotFoundException(
                NotFoundException.CANDIDATE_NOT_FOUND, "Candidate " + candidateId + " does not exist"));
    }

    private void checkUnique(UUID electionId, UUID ownId, ListFields fields) {
        for (CandidateList other : lists.findByElection(electionId)) {
            if (other.id().equals(ownId)) {
                continue;
            }
            if (other.name().equalsIgnoreCase(fields.name())) {
                throw new DuplicateException(DuplicateException.DUPLICATE_LIST_NAME,
                        "A list named " + fields.name() + " already runs in this election");
            }
            if (other.ballotNumber() == fields.ballotNumber()) {
                throw new DuplicateException(DuplicateException.DUPLICATE_BALLOT_NUMBER,
                        "Ballot number " + fields.ballotNumber() + " is taken in this election");
            }
        }
    }

    private static ListFields clean(ListFields fields) {
        String acronym = fields.acronym() == null || fields.acronym().isBlank() ? null
                : fields.acronym().trim().toUpperCase(Locale.ROOT);
        String color = fields.color() == null || fields.color().isBlank() ? DEFAULT_COLOR
                : fields.color().trim().toUpperCase(Locale.ROOT);
        return new ListFields(fields.name().trim(), acronym, fields.ballotNumber(), color);
    }
}
