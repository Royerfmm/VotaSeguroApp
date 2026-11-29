package com.votaseguro.desktop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.VoterRegistryApi;
import com.votaseguro.desktop.api.dto.VoterResponse;
import com.votaseguro.desktop.session.Session;
import com.votaseguro.desktop.verification.IdentityVerification;
import com.votaseguro.desktop.verification.VerificationOutcome;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IdentityVerificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T14:00:00Z");

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final Session session = new Session(clock);
    private RuntimeException lookupFailure;
    private boolean active = true;
    private IdentityVerificationService service;

    @BeforeEach
    void setUp() {
        session.start("jwt", NOW.plusSeconds(1800), "officer", List.of("VOTER", "POLLING_OFFICER"), false);
        VoterRegistryApi api = new VoterRegistryApi(null, null) {
            @Override
            public VoterResponse findByNationalId(String nationalId, String token) {
                if (lookupFailure != null) {
                    throw lookupFailure;
                }
                return new VoterResponse("v1", nationalId, "Carlos", "Benitez", LocalDate.of(1990, 5, 20),
                        active);
            }
        };
        service = new IdentityVerificationService(new VoterLookupService(api, session), session, clock);
    }

    @Test
    void confirmsIdentityOfLookedUpVoter() {
        service.lookUp("0912345675");

        IdentityVerification verification = service.confirm();

        assertThat(verification).isEqualTo(new IdentityVerification("0912345675", "Carlos Benitez",
                VerificationOutcome.CONFIRMED, "officer", NOW));
        assertThat(service.pending()).isEmpty();
        assertThat(service.history()).containsExactly(verification);
    }

    @Test
    void recordsRejectedIdentity() {
        service.lookUp("0912345675");

        IdentityVerification verification = service.reject();

        assertThat(verification.outcome()).isEqualTo(VerificationOutcome.REJECTED);
        assertThat(service.count(VerificationOutcome.REJECTED)).isEqualTo(1);
        assertThat(service.count(VerificationOutcome.CONFIRMED)).isZero();
    }

    @Test
    void cannotDecideWithoutLookingUpVoter() {
        assertThatThrownBy(service::confirm).isInstanceOf(NoPendingVoterException.class);
        assertThat(service.history()).isEmpty();
    }

    @Test
    void failedLookupClearsPreviousVoter() {
        service.lookUp("0912345675");
        lookupFailure = new ApiException(404, "VOTER_NOT_FOUND", "Not found", List.of(), "t1");

        assertThatThrownBy(() -> service.lookUp("1712345675")).isInstanceOf(ApiException.class);

        assertThat(service.pending()).isEmpty();
        assertThatThrownBy(service::confirm).isInstanceOf(NoPendingVoterException.class);
    }

    @Test
    void decisionRequiresActiveSession() {
        service.lookUp("0912345675");
        session.end();

        assertThatThrownBy(service::confirm).isInstanceOf(NotSignedInException.class);
        assertThat(service.history()).isEmpty();
    }

    @Test
    void resetForgetsVerifications() {
        service.lookUp("0912345675");
        service.confirm();
        service.lookUp("0912345675");

        service.reset();

        assertThat(service.history()).isEmpty();
        assertThat(service.pending()).isEmpty();
    }

    @Test
    void inactiveVoterCannotBeConfirmedButCanBeRejected() {
        active = false;
        service.lookUp("0912345675");

        assertThatThrownBy(service::confirm).isInstanceOf(VoterInactiveException.class);
        assertThat(service.history()).isEmpty();
        assertThat(service.reject().outcome()).isEqualTo(VerificationOutcome.REJECTED);
    }
}
