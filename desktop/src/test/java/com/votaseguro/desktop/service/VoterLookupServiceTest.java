package com.votaseguro.desktop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.VoterRegistryApi;
import com.votaseguro.desktop.api.dto.VoterResponse;
import com.votaseguro.desktop.session.Session;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class VoterLookupServiceTest {

    private final Session session = new Session();
    private final AtomicInteger calls = new AtomicInteger();

    @Test
    void findsVoterWithSessionToken() {
        session.start("jwt", Instant.now().plusSeconds(600), "officer", List.of("VOTER", "POLLING_OFFICER"), false);
        VoterLookupService service = new VoterLookupService(fakeApi(null), session);

        VoterResponse voter = service.findByNationalId(" 0912345675 ");

        assertThat(voter.firstName()).isEqualTo("Carlos");
        assertThat(calls).hasValue(1);
    }

    @Test
    void rejectsInvalidNationalIdWithoutCallingServer() {
        session.start("jwt", Instant.now().plusSeconds(600), "officer", List.of("VOTER", "POLLING_OFFICER"), false);
        VoterLookupService service = new VoterLookupService(fakeApi(null), session);

        assertThatThrownBy(() -> service.findByNationalId("1712345676"))
                .isInstanceOf(InvalidNationalIdException.class);
        assertThat(calls).hasValue(0);
    }

    @Test
    void requiresActiveSession() {
        session.start("jwt", Instant.now().minusSeconds(1), "officer", List.of("VOTER", "POLLING_OFFICER"), false);
        VoterLookupService service = new VoterLookupService(fakeApi(null), session);

        assertThatThrownBy(() -> service.findByNationalId("0912345675")).isInstanceOf(NotSignedInException.class);
    }

    @Test
    void endsSessionWhenServerRejectsToken() {
        session.start("jwt", Instant.now().plusSeconds(600), "officer", List.of("VOTER", "POLLING_OFFICER"), false);
        VoterLookupService service = new VoterLookupService(
                fakeApi(new ApiException(401, null, "Unauthorized", List.of(), "t1")), session);

        assertThatThrownBy(() -> service.findByNationalId("0912345675")).isInstanceOf(ApiException.class);
        assertThat(session.current()).isEmpty();
    }

    private VoterRegistryApi fakeApi(RuntimeException failure) {
        return new VoterRegistryApi(null, null) {
            @Override
            public VoterResponse findByNationalId(String nationalId, String token) {
                calls.incrementAndGet();
                if (failure != null) {
                    throw failure;
                }
                assertThat(token).isEqualTo("jwt");
                return new VoterResponse("v1", nationalId, "Carlos", "Benitez", LocalDate.of(1990, 5, 20),
                        true);
            }
        };
    }
}
