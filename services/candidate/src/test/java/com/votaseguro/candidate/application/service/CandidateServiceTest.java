package com.votaseguro.candidate.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.candidate.application.port.in.ManageCandidateListsUseCase.ListFields;
import com.votaseguro.candidate.domain.exception.CandidateRuleException;
import com.votaseguro.candidate.domain.exception.DuplicateException;
import com.votaseguro.candidate.domain.exception.InvalidNationalIdException;
import com.votaseguro.candidate.domain.exception.NotFoundException;
import com.votaseguro.candidate.domain.model.Ballot;
import com.votaseguro.candidate.domain.model.Candidate;
import com.votaseguro.candidate.domain.model.CandidateList;
import com.votaseguro.candidate.domain.model.ElectionSnapshot;
import com.votaseguro.candidate.domain.model.RegisteredVoter;
import com.votaseguro.candidate.support.InMemoryCandidates;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CandidateServiceTest {

    private static final UUID ELECTION = UUID.randomUUID();
    private static final ElectionSnapshot.Position RECTOR = new ElectionSnapshot.Position(UUID.randomUUID(),
            "Rector", 1);
    private static final ElectionSnapshot.Position DEAN = new ElectionSnapshot.Position(UUID.randomUUID(), "Dean", 2);
    private static final String ANA = "1712345675";
    private static final String LUIS = "0912345675";
    private static final String INACTIVE = "1750000000";

    private final InMemoryCandidates store = new InMemoryCandidates();
    private final Map<UUID, ElectionSnapshot> elections = new HashMap<>();
    private final Map<String, RegisteredVoter> voters = new HashMap<>();
    private final List<String> log = new ArrayList<>();
    private CandidateService service;

    @BeforeEach
    void setUp() {
        elections.put(ELECTION, election("DRAFT"));
        voters.put(ANA, new RegisteredVoter(ANA, "Ana", "Paredes", true));
        voters.put(LUIS, new RegisteredVoter(LUIS, "Luis", "Mora", true));
        voters.put(INACTIVE, new RegisteredVoter(INACTIVE, "Old", "Voter", false));
        service = new CandidateService(store, store, id -> Optional.ofNullable(elections.get(id)),
                id -> Optional.ofNullable(voters.get(id)),
                (txn, operation, outcome, subject, by) -> log.add(operation + ":" + outcome),
                Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC));
    }

    private static ElectionSnapshot election(String status) {
        return new ElectionSnapshot(ELECTION, "FEUE-2027", "Council", LocalDate.of(2027, 1, 20), status,
                List.of(RECTOR, DEAN));
    }

    private CandidateList list(String name, int number) {
        return service.create(ELECTION, new ListFields(" " + name + " ", "ab", number, null), "t", "admin");
    }

    @Test
    void createsAListWithCleanValues() {
        CandidateList list = list("Movimiento A", 1);

        assertThat(list.name()).isEqualTo("Movimiento A");
        assertThat(list.acronym()).isEqualTo("AB");
        assertThat(list.color()).isEqualTo(CandidateService.DEFAULT_COLOR);
        assertThat(log).containsExactly("LIST_CREATE:SUCCESS");
    }

    @Test
    void listNamesAndBallotNumbersAreUniquePerElection() {
        CandidateList first = list("Movimiento A", 1);

        assertDuplicate(() -> list("movimiento a", 2), DuplicateException.DUPLICATE_LIST_NAME);
        assertDuplicate(() -> list("Movimiento B", 1), DuplicateException.DUPLICATE_BALLOT_NUMBER);
        CandidateList updated = service.update(first.id(), new ListFields("Movimiento A", null, 1, "#c62828"), null,
                "t", "admin");
        assertThat(updated.color()).isEqualTo("#C62828");
        assertThat(updated.acronym()).isNull();
    }

    @Test
    void addsActiveVotersOncePerElectionAndOncePerPositionInAList() {
        CandidateList a = list("A", 1);
        CandidateList b = list("B", 2);

        Candidate ana = service.add(a.id(), ANA, RECTOR.id(), "t", "admin");
        assertThat(ana.fullName()).isEqualTo("Ana Paredes");
        assertThat(ana.positionName()).isEqualTo("Rector");

        assertDuplicate(() -> service.add(b.id(), ANA, DEAN.id(), "t", "admin"),
                DuplicateException.DUPLICATE_CANDIDATE);
        assertDuplicate(() -> service.add(a.id(), LUIS, RECTOR.id(), "t", "admin"),
                DuplicateException.POSITION_TAKEN);
        assertRule(() -> service.add(a.id(), INACTIVE, DEAN.id(), "t", "admin"),
                CandidateRuleException.CANDIDATE_VOTER_INACTIVE);
        assertRule(() -> service.add(a.id(), "0102030400", DEAN.id(), "t", "admin"),
                CandidateRuleException.CANDIDATE_NOT_REGISTERED_VOTER);
        assertThatThrownBy(() -> service.add(a.id(), "1234567890", DEAN.id(), "t", "admin"))
                .isInstanceOf(InvalidNationalIdException.class);
        assertThatThrownBy(() -> service.add(a.id(), LUIS, UUID.randomUUID(), "t", "admin"))
                .isInstanceOfSatisfying(NotFoundException.class,
                        ex -> assertThat(ex.code()).isEqualTo(NotFoundException.POSITION_NOT_FOUND));
        assertThat(log).contains("CANDIDATE_ADD:REJECTED");
    }

    @Test
    void movesACandidateToAFreePosition() {
        CandidateList a = list("A", 1);
        Candidate ana = service.add(a.id(), ANA, RECTOR.id(), "t", "admin");
        service.add(a.id(), LUIS, DEAN.id(), "t", "admin");

        assertDuplicate(() -> service.changePosition(ana.id(), DEAN.id(), null, "t", "admin"),
                DuplicateException.POSITION_TAKEN);
        assertThat(service.changePosition(ana.id(), RECTOR.id(), null, "t", "admin").positionId())
                .isEqualTo(RECTOR.id());
        assertThat(service.findByList(a.id())).extracting(Candidate::positionName).containsExactly("Dean", "Rector");
    }

    @Test
    void nothingChangesOnceTheElectionIsScheduled() {
        CandidateList a = list("A", 1);
        Candidate ana = service.add(a.id(), ANA, RECTOR.id(), "t", "admin");
        elections.put(ELECTION, election("SCHEDULED"));

        assertRule(() -> list("B", 2), CandidateRuleException.ELECTION_NOT_EDITABLE);
        assertRule(() -> service.add(a.id(), LUIS, DEAN.id(), "t", "admin"),
                CandidateRuleException.ELECTION_NOT_EDITABLE);
        assertRule(() -> service.remove(ana.id(), "t", "admin"), CandidateRuleException.ELECTION_NOT_EDITABLE);
        assertRule(() -> service.delete(a.id(), "t", "admin"), CandidateRuleException.ELECTION_NOT_EDITABLE);
    }

    @Test
    void deletingAListRemovesItsCandidates() {
        CandidateList a = list("A", 1);
        Candidate ana = service.add(a.id(), ANA, RECTOR.id(), "t", "admin");
        service.remove(ana.id(), "t", "admin");
        service.add(a.id(), LUIS, RECTOR.id(), "t", "admin");

        service.delete(a.id(), "t", "admin");

        assertThat(store.candidates).isEmpty();
        assertThatThrownBy(() -> service.get(a.id())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void theBallotIsGroupedByPositionAndOrderedByListNumber() {
        CandidateList b = list("B", 2);
        CandidateList a = list("A", 1);
        service.add(b.id(), LUIS, RECTOR.id(), "t", "admin");
        service.add(a.id(), ANA, RECTOR.id(), "t", "admin");

        assertRule(() -> service.ballot(ELECTION, false), CandidateRuleException.BALLOT_NOT_PUBLISHED);
        Ballot preview = service.ballot(ELECTION, true);
        elections.put(ELECTION, election("OPEN"));
        Ballot ballot = service.ballot(ELECTION, false);

        assertThat(preview.sections()).hasSize(2);
        assertThat(ballot.sections()).extracting(s -> s.position().name()).containsExactly("Rector", "Dean");
        assertThat(ballot.sections().get(0).options()).extracting(o -> o.list().name()).containsExactly("A", "B");
        assertThat(ballot.sections().get(1).options()).isEmpty();
    }

    @Test
    void anUnknownElectionIsNotFound() {
        assertThatThrownBy(() -> service.create(UUID.randomUUID(), new ListFields("A", null, 1, null), "t", "admin"))
                .isInstanceOfSatisfying(NotFoundException.class,
                        ex -> assertThat(ex.code()).isEqualTo(NotFoundException.ELECTION_NOT_FOUND));
    }

    private static void assertRule(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(CandidateRuleException.class,
                ex -> assertThat(ex.code()).isEqualTo(code));
    }

    private static void assertDuplicate(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(DuplicateException.class,
                ex -> assertThat(ex.code()).isEqualTo(code));
    }
}
