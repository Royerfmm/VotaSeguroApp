package com.votaseguro.desktop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.desktop.api.VoterRegistryApi;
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
        wizard = new CastVoteWizard(verificationService);
    }

    @Test
    void walksFromIdentityToBallotToConfirmationAndBack() {
        assertThat(wizard.step()).isEqualTo(Step.IDENTITY);

        wizard.lookUp("1712345675");
        wizard.confirmIdentity();
        assertThat(wizard.step()).isEqualTo(Step.BALLOT);
        assertThat(wizard.verified().orElseThrow().fullName()).isEqualTo("Maria Andrade");

        wizard.continueToConfirmation();
        assertThat(wizard.step()).isEqualTo(Step.CONFIRMATION);

        wizard.nextVoter();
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
}
