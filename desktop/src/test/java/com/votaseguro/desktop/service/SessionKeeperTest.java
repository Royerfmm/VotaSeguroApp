package com.votaseguro.desktop.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.votaseguro.desktop.api.ConnectionException;
import com.votaseguro.desktop.session.Session;
import com.votaseguro.desktop.support.FakeAuthApi;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SessionKeeperTest {

    private final Session session = new Session();
    private final FakeAuthApi authApi = new FakeAuthApi();
    private final AtomicInteger ended = new AtomicInteger();
    private final SessionKeeper keeper = new SessionKeeper(authApi, session, ended::incrementAndGet);

    private void signIn(long secondsLeft) {
        session.start("jwt-1", Instant.now().plusSeconds(secondsLeft), "officer", List.of("POLLING_OFFICER"), false);
    }

    @Test
    void sendsAHeartbeatWhileTheTokenHasTimeLeft() {
        signIn(1800);

        keeper.beat();

        assertThat(authApi.calls).containsExactly("heartbeat:jwt-1");
        assertThat(ended).hasValue(0);
    }

    @Test
    void renewsTheTokenWhenLessThanFiveMinutesAreLeft() {
        signIn(120);

        keeper.beat();

        assertThat(authApi.calls).containsExactly("refresh:jwt-1");
        assertThat(session.current().orElseThrow().accessToken()).isEqualTo("jwt-refreshed");
    }

    @Test
    void endsOnceWhenTheServerSaysTheSessionEnded() {
        signIn(1800);
        authApi.failure = FakeAuthApi.status(401, "SESSION_ENDED");

        keeper.beat();
        keeper.beat();

        assertThat(ended).hasValue(1);
    }

    @Test
    void keepsTheSessionWhenTheNetworkIsDown() {
        signIn(1800);
        authApi.failure = new ConnectionException("down", null);

        keeper.beat();

        assertThat(ended).hasValue(0);
    }

    @Test
    void endsWhenTheTokenExpiredWithoutRenewal() {
        signIn(-1);

        keeper.beat();

        assertThat(ended).hasValue(1);
        assertThat(authApi.calls).isEmpty();
    }
}
