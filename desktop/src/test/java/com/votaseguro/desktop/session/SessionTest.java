package com.votaseguro.desktop.session;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class SessionTest {

    private static final Instant NOW = Instant.parse("2026-12-01T14:00:00Z");

    private static final List<String> OFFICER_ROLES = List.of("VOTER", "POLLING_OFFICER");

    private final Session session = new Session(Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void reportsTimeLeftBeforeExpiry() {
        session.start("jwt", NOW.plus(Duration.ofMinutes(30)), "officer", OFFICER_ROLES, false);

        assertThat(session.remaining()).isEqualTo(Duration.ofMinutes(30));
        assertThat(session.current()).isPresent();
    }

    @Test
    void expiredSessionHasNoTimeLeft() {
        session.start("jwt", NOW.minusSeconds(1), "officer", OFFICER_ROLES, false);

        assertThat(session.remaining()).isZero();
        assertThat(session.current()).isEmpty();
    }

    @Test
    void noSessionHasNoTimeLeft() {
        assertThat(session.remaining()).isZero();
    }

    @Test
    void replacingTheTokenKeepsTheOfficerAndClearsThePasswordChange() {
        session.start("temporary", NOW.plus(Duration.ofMinutes(30)), "officer", OFFICER_ROLES, true);

        session.replaceToken("renewed", NOW.plus(Duration.ofMinutes(60)), false);

        Session.Current current = session.current().orElseThrow();
        assertThat(current.accessToken()).isEqualTo("renewed");
        assertThat(current.username()).isEqualTo("officer");
        assertThat(current.roles()).isEqualTo(OFFICER_ROLES);
        assertThat(current.mustChangePassword()).isFalse();
    }

    @Test
    void lastKnownSessionIsKeptAfterTheTokenExpiresSoTheAppCanSignOut() {
        session.start("jwt", NOW.minusSeconds(1), "officer", OFFICER_ROLES, false);

        assertThat(session.lastKnown()).isPresent();
    }
}
