package com.votaseguro.election.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.votaseguro.election.application.port.in.ElectionFields;
import com.votaseguro.election.application.port.out.TransactionLogPort;
import com.votaseguro.election.domain.exception.DuplicateElectionCodeException;
import com.votaseguro.election.domain.exception.ElectionNotFoundException;
import com.votaseguro.election.domain.exception.ElectionRuleException;
import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionPosition;
import com.votaseguro.election.domain.model.ElectionScope;
import com.votaseguro.election.domain.model.ElectionStatus;
import com.votaseguro.election.support.InMemoryElections;
import com.votaseguro.election.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ElectionServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-10T12:00:00Z");
    private static final LocalDate TOMORROW = LocalDate.of(2027, 1, 11);
    private static final Set<String> FACULTIES = Set.of("FICA", "FCA");

    private final InMemoryElections elections = new InMemoryElections();
    private final List<String> log = new ArrayList<>();
    private final TransactionLogPort transactionLog = (txn, operation, outcome, subject, by) ->
            log.add(operation + ":" + outcome);
    private MutableClock clock;
    private ElectionService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(NOW);
        service = new ElectionService(elections, FACULTIES::contains, transactionLog, clock,
                new VotingDay(LocalTime.of(7, 0), LocalTime.of(17, 0), ZoneId.of("America/Guayaquil")));
    }

    private static final List<ElectionFields.PositionField> POSITIONS = List.of(
            new ElectionFields.PositionField(null, " Rector "), new ElectionFields.PositionField(null, "Vicerrector"));

    private static ElectionFields fields(LocalDate date) {
        return new ElectionFields(" Student council ", "  ", ElectionScope.UNIVERSITY, null, date, POSITIONS);
    }

    private Election draft() {
        return service.create("feue-2027", fields(TOMORROW), "txn-1", "admin");
    }

    @Test
    void createsADraftWithANormalizedCode() {
        Election election = draft();

        assertThat(election.status()).isEqualTo(ElectionStatus.DRAFT);
        assertThat(election.code()).isEqualTo("FEUE-2027");
        assertThat(election.name()).isEqualTo("Student council");
        assertThat(election.description()).isNull();
        assertThat(election.votingDate()).isEqualTo(TOMORROW);
        assertThat(election.startsAt()).isEqualTo(Instant.parse("2027-01-11T12:00:00Z"));
        assertThat(election.endsAt()).isEqualTo(Instant.parse("2027-01-11T22:00:00Z"));
        assertThat(log).containsExactly("ELECTION_CREATE:SUCCESS");
    }

    @Test
    void rejectsADuplicateCode() {
        draft();

        assertThatThrownBy(this::draft).isInstanceOf(DuplicateElectionCodeException.class);
        assertThat(log).contains("ELECTION_CREATE:REJECTED");
    }

    @Test
    void theVotingDayMustBeAhead() {
        // NOW is 07:00 in Ecuador: today already opened, so only tomorrow on is accepted.
        assertRule(() -> service.create("A-1", fields(LocalDate.of(2027, 1, 10)), "t", "admin"),
                ElectionRuleException.INVALID_ELECTION_DATES);
        assertRule(() -> service.create("A-2", fields(LocalDate.of(2027, 1, 9)), "t", "admin"),
                ElectionRuleException.INVALID_ELECTION_DATES);
        assertRule(() -> service.create("A-3", fields(null), "t", "admin"),
                ElectionRuleException.INVALID_ELECTION_DATES);
    }

    @Test
    void aFacultyElectionNeedsAKnownFaculty() {
        Election election = service.create("FICA-1", new ElectionFields("Faculty board", "Board", ElectionScope.FACULTY,
                "fica", TOMORROW, POSITIONS), "t", "admin");

        assertThat(election.facultyCode()).isEqualTo("FICA");
        assertRule(() -> service.create("X-1", new ElectionFields("Board", null, ElectionScope.FACULTY, "NOPE",
                TOMORROW, POSITIONS), "t", "admin"), ElectionRuleException.UNKNOWN_FACULTY);
        assertRule(() -> service.create("X-2", new ElectionFields("Board", null, ElectionScope.FACULTY, null,
                TOMORROW, POSITIONS), "t", "admin"), ElectionRuleException.UNKNOWN_FACULTY);
    }

    @Test
    void aUniversityElectionIgnoresTheFaculty() {
        Election election = service.create("U-1", new ElectionFields("Rector", null, ElectionScope.UNIVERSITY, "FICA",
                TOMORROW, POSITIONS), "t", "admin");

        assertThat(election.facultyCode()).isNull();
    }

    @Test
    void updatesOnlyDrafts() {
        Election election = draft();
        LocalDate newDate = TOMORROW.plusDays(1);

        Election updated = service.update(election.id(), new ElectionFields("New name", "Desc",
                ElectionScope.UNIVERSITY, null, newDate, POSITIONS), election.version(), "t", "admin");
        assertThat(updated.name()).isEqualTo("New name");
        assertThat(updated.votingDate()).isEqualTo(newDate);
        assertThat(updated.code()).isEqualTo("FEUE-2027");

        service.changeStatus(election.id(), ElectionStatus.SCHEDULED, "t", "admin");
        assertRule(() -> service.update(election.id(), fields(newDate), null, "t", "admin"),
                ElectionRuleException.ELECTION_NOT_EDITABLE);
    }

    @Test
    void followsTheLifeCycle() {
        Election election = draft();

        assertThat(service.changeStatus(election.id(), ElectionStatus.SCHEDULED, "t", "admin").status())
                .isEqualTo(ElectionStatus.SCHEDULED);
        assertThat(service.changeStatus(election.id(), ElectionStatus.DRAFT, "t", "admin").status())
                .isEqualTo(ElectionStatus.DRAFT);
        assertThat(service.changeStatus(election.id(), ElectionStatus.CANCELLED, "t", "admin").status())
                .isEqualTo(ElectionStatus.CANCELLED);
        assertRule(() -> service.changeStatus(election.id(), ElectionStatus.DRAFT, "t", "admin"),
                ElectionRuleException.INVALID_STATUS_TRANSITION);
    }

    @Test
    void anAdministratorCannotOpenAnElectionEarly() {
        Election election = draft();
        service.changeStatus(election.id(), ElectionStatus.SCHEDULED, "t", "admin");

        assertRule(() -> service.changeStatus(election.id(), ElectionStatus.OPEN, "t", "admin"),
                ElectionRuleException.INVALID_STATUS_TRANSITION);
    }

    @Test
    void cannotScheduleADraftWhoseStartAlreadyPassed() {
        Election election = draft();
        clock.advance(Duration.ofDays(2));

        assertRule(() -> service.changeStatus(election.id(), ElectionStatus.SCHEDULED, "t", "admin"),
                ElectionRuleException.INVALID_ELECTION_DATES);
    }

    @Test
    void theSchedulerOpensAndClosesOnTime() {
        Election election = draft();
        service.changeStatus(election.id(), ElectionStatus.SCHEDULED, "t", "admin");
        Election otherDraft = service.create("OTHER", fields(TOMORROW), "t", "admin");

        assertThat(service.advance()).isZero();
        clock.advance(Duration.ofDays(1));
        assertThat(service.advance()).isEqualTo(1);
        assertThat(service.get(election.id()).status()).isEqualTo(ElectionStatus.OPEN);
        assertThat(service.current()).extracting(Election::id).containsExactly(election.id());

        clock.advance(Duration.ofHours(10));
        assertThat(service.advance()).isEqualTo(1);
        assertThat(service.get(election.id()).status()).isEqualTo(ElectionStatus.CLOSED);
        assertThat(service.get(otherDraft.id()).status()).isEqualTo(ElectionStatus.DRAFT);
        assertThat(log).contains("ELECTION_OPEN:SUCCESS", "ELECTION_CLOSED:SUCCESS");
    }

    @Test
    void anOpenElectionCanBeClosedEarlyButNotCancelled() {
        Election election = draft();
        service.changeStatus(election.id(), ElectionStatus.SCHEDULED, "t", "admin");
        clock.advance(Duration.ofDays(1));
        service.advance();

        assertRule(() -> service.changeStatus(election.id(), ElectionStatus.CANCELLED, "t", "admin"),
                ElectionRuleException.INVALID_STATUS_TRANSITION);
        assertThat(service.changeStatus(election.id(), ElectionStatus.CLOSED, "t", "admin").status())
                .isEqualTo(ElectionStatus.CLOSED);
    }

    @Test
    void positionsAreNumberedInOrderAndKeepTheirIds() {
        Election election = draft();
        assertThat(election.positions()).extracting(ElectionPosition::name, ElectionPosition::displayOrder)
                .containsExactly(tuple("Rector", 1), tuple("Vicerrector", 2));
        UUID rector = election.positions().get(0).id();
        UUID vice = election.positions().get(1).id();

        Election updated = service.update(election.id(), new ElectionFields("Council", null, ElectionScope.UNIVERSITY,
                null, TOMORROW, List.of(new ElectionFields.PositionField(vice, "Vicerrectora"),
                new ElectionFields.PositionField(null, "rector"), new ElectionFields.PositionField(null, "Dean"))),
                null, "t", "admin");

        assertThat(updated.positions()).extracting(ElectionPosition::id).startsWith(vice, rector);
        assertThat(updated.positions()).extracting(ElectionPosition::name)
                .containsExactly("Vicerrectora", "rector", "Dean");
    }

    @Test
    void rejectsMissingRepeatedOrTooManyPositions() {
        assertRule(() -> service.create("P-1", new ElectionFields("Council", null, ElectionScope.UNIVERSITY, null,
                TOMORROW, List.of()), "t", "admin"), ElectionRuleException.INVALID_POSITIONS);
        assertRule(() -> service.create("P-2", new ElectionFields("Council", null, ElectionScope.UNIVERSITY, null,
                TOMORROW, List.of(new ElectionFields.PositionField(null, "Dean"),
                new ElectionFields.PositionField(null, " dean"))), "t", "admin"),
                ElectionRuleException.INVALID_POSITIONS);
        List<ElectionFields.PositionField> eleven = java.util.stream.IntStream.rangeClosed(1, 11)
                .mapToObj(i -> new ElectionFields.PositionField(null, "Position " + i)).toList();
        assertRule(() -> service.create("P-3", new ElectionFields("Council", null, ElectionScope.UNIVERSITY, null,
                TOMORROW, eleven), "t", "admin"), ElectionRuleException.INVALID_POSITIONS);
    }

    @Test
    void searchLimitsThePageSizeAndTrimsTheText() {
        draft();

        assertThat(service.search(null, "  student ", -1, 1000).size()).isEqualTo(ElectionService.MAX_PAGE_SIZE);
        assertThat(service.search(ElectionStatus.OPEN, null, 0, 20).items()).isEmpty();
        assertThat(service.search(null, " ", 0, 20).items()).hasSize(1);
    }

    @Test
    void anUnknownElectionIsNotFound() {
        assertThatThrownBy(() -> service.get(UUID.randomUUID())).isInstanceOf(ElectionNotFoundException.class);
    }

    private static void assertRule(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ElectionRuleException.class,
                ex -> assertThat(ex.code()).isEqualTo(code));
    }
}
