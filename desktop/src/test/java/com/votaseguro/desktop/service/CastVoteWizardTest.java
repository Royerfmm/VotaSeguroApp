package com.votaseguro.desktop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.desktop.api.ElectionApi;
import com.votaseguro.desktop.api.VoterRegistryApi;
import com.votaseguro.desktop.api.dto.BallotResponse;
import com.votaseguro.desktop.api.dto.ElectionSummary;
import com.votaseguro.desktop.api.dto.VoterResponse;
import com.votaseguro.desktop.service.CastVoteWizard.Step;
import com.votaseguro.desktop.session.Session;
import com.votaseguro.desktop.verification.VerificationOutcome;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CastVoteWizardTest {

    private final Session session = new Session();
    private boolean active = true;
    private IdentityVerificationService verificationService;
    private CastVoteWizard wizard;
    private List<ElectionSummary> elections = List.of(OPEN);

    private static final ElectionSummary OPEN = new ElectionSummary("e1", "FEUE-2027", "FEUE 2027",
            LocalDate.of(2027, 3, 10), Instant.parse("2027-03-10T12:00:00Z"), Instant.parse("2027-03-10T22:00:00Z"),
            "OPEN");
    private static final BallotResponse BALLOT = new BallotResponse("e1", "FEUE-2027", "FEUE 2027",
            LocalDate.of(2027, 3, 10), "OPEN", List.of(
            new BallotResponse.Section("p1", "Presidente", 1, List.of(
                    new BallotResponse.Option("c1", "Ana Perez", "l1", "Unidad", "UN", 1, "#1F4E79"),
                    new BallotResponse.Option("c2", "Luis Mora", "l2", "Cambio", "CA", 2, "#AA0000"))),
            new BallotResponse.Section("p2", "Secretario", 2, List.of(
                    new BallotResponse.Option("c3", "Rosa Vega", "l1", "Unidad", "UN", 1, "#1F4E79")))));

    @BeforeEach
    void setUp() {
        session.start("jwt", Instant.now().plusSeconds(1800), "officer", List.of("POLLING_OFFICER"), false);
        VoterRegistryApi api = new VoterRegistryApi(null, null) {
            @Override
            public VoterResponse findByNationalId(String nationalId, String token) {
                return new VoterResponse("v1", nationalId, "Maria", "Andrade", LocalDate.of(1995, 3, 14), active);
            }
        };
        verificationService = new IdentityVerificationService(new VoterLookupService(api, session), session);
        ElectionApi electionApi = new ElectionApi(null, null) {
            @Override
            public List<ElectionSummary> currentElections(String token) {
                return elections;
            }

            @Override
            public BallotResponse ballot(String electionId, String token) {
                return BALLOT;
            }
        };
        wizard = new CastVoteWizard(verificationService, new BallotService(electionApi, session));
    }

    @Test
    void walksFromIdentityToBallotToConfirmationAndBack() {
        assertThat(wizard.step()).isEqualTo(Step.IDENTITY);

        wizard.lookUp("1712345675");
        wizard.confirmIdentity();
        assertThat(wizard.step()).isEqualTo(Step.BALLOT);
        assertThat(wizard.verified().orElseThrow().fullName()).isEqualTo("Maria Andrade");

        assertThatThrownBy(wizard::continueToConfirmation).isInstanceOf(IllegalStateException.class);
        assertThat(wizard.loadBallot().sections()).hasSize(2);
        wizard.continueToConfirmation();
        assertThat(wizard.step()).isEqualTo(Step.CONFIRMATION);

        wizard.nextVoter();
        assertThat(wizard.ballot()).isEmpty();
        assertThat(wizard.step()).isEqualTo(Step.IDENTITY);
        assertThat(wizard.verified()).isEmpty();
        assertThat(verificationService.count(VerificationOutcome.CONFIRMED)).isEqualTo(1);
    }

    @Test
    void identityThatDoesNotMatchStaysOnTheFirstStep() {
        wizard.lookUp("1712345675");

        wizard.rejectIdentity();

        assertThat(wizard.step()).isEqualTo(Step.IDENTITY);
        assertThat(verificationService.count(VerificationOutcome.REJECTED)).isEqualTo(1);
    }

    @Test
    void inactiveVoterNeverReachesTheBallot() {
        active = false;
        wizard.lookUp("1712345675");

        assertThatThrownBy(wizard::confirmIdentity).isInstanceOf(VoterInactiveException.class);
        assertThat(wizard.step()).isEqualTo(Step.IDENTITY);
    }

    @Test
    void stepsCannotBeSkipped() {
        assertThatThrownBy(wizard::continueToConfirmation).isInstanceOf(IllegalStateException.class);
        wizard.lookUp("1712345675");
        wizard.confirmIdentity();
        assertThatThrownBy(() -> wizard.lookUp("0912345675")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void oneMarkPerAuthorityAndBlankByDefault() {
        wizard.lookUp("1712345675");
        wizard.confirmIdentity();
        wizard.loadBallot();

        wizard.choose("p1", "c1");
        wizard.choose("p1", "c2");
        assertThat(wizard.choices()).containsExactly(java.util.Map.entry("p1", "c2"));

        wizard.choose("p1", null);
        assertThat(wizard.choices()).isEmpty();
    }

    @Test
    void candidatesMustRunForTheAuthority() {
        wizard.lookUp("1712345675");
        wizard.confirmIdentity();
        assertThatThrownBy(() -> wizard.choose("p1", "c1")).isInstanceOf(IllegalStateException.class);
        wizard.loadBallot();

        assertThatThrownBy(() -> wizard.choose("p2", "c1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> wizard.choose("p9", "c1")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void noBallotWhenNoElectionIsOpen() {
        elections = List.of(new ElectionSummary("e2", "X", "Later", LocalDate.of(2027, 5, 1),
                Instant.parse("2027-05-01T12:00:00Z"), Instant.parse("2027-05-01T22:00:00Z"), "SCHEDULED"));
        wizard.lookUp("1712345675");
        wizard.confirmIdentity();

        assertThatThrownBy(wizard::loadBallot).isInstanceOf(NoOpenElectionException.class);
        assertThat(wizard.ballot()).isEmpty();
    }

    @Test
    void rejectedTokenEndsTheSessionWhileLoadingTheBallot() {
        BallotService failing = new BallotService(new ElectionApi(null, null) {
            @Override
            public List<ElectionSummary> currentElections(String token) {
                throw new com.votaseguro.desktop.api.ApiException(401, null, null, List.of(), "t1");
            }
        }, session);

        assertThatThrownBy(failing::openBallot).isInstanceOf(com.votaseguro.desktop.api.ApiException.class);
        assertThat(session.current()).isEmpty();
        assertThatThrownBy(failing::openBallot).isInstanceOf(NotSignedInException.class);
    }
}
