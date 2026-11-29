package com.votaseguro.desktop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.desktop.api.ConnectionException;
import com.votaseguro.desktop.session.Session;
import com.votaseguro.desktop.support.FakeAuthApi;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoginServiceTest {

    private final Session session = new Session();
    private final FakeAuthApi authApi = new FakeAuthApi();
    private final LoginService service = new LoginService(authApi, session, "MESA-01");

    @Test
    void startsSessionForAVoterWhoIsAlsoPollingOfficer() {
        Session.Current user = service.login(" 1712345675 ", "secret");

        assertThat(user.username()).isEqualTo("1712345675");
        assertThat(user.accessToken()).isEqualTo("jwt-1");
        assertThat(user.roles()).containsExactly("VOTER", "POLLING_OFFICER");
        assertThat(authApi.lastDeviceLabel).isEqualTo("MESA-01");
        assertThat(service.currentUser()).isEqualTo(user);
    }

    @Test
    void rejectsOtherRolesAndClosesTheirSessionOnTheServer() {
        authApi.roles = List.of("VOTER");

        assertThatThrownBy(() -> service.login("1712345675", "secret")).isInstanceOf(RoleNotAllowedException.class);
        assertThat(session.current()).isEmpty();
        assertThat(authApi.calls).containsExactly("login:1712345675", "logout:jwt-1");
    }

    @Test
    void keepsTheTemporaryPasswordFlagUntilThePasswordChanges() {
        authApi.mustChangePassword = true;
        assertThat(service.login("1712345675", "Temp-Pass-1").mustChangePassword()).isTrue();

        service.changePassword("Temp-Pass-1", "NuevaClave2026");

        assertThat(service.currentUser().mustChangePassword()).isFalse();
        assertThat(service.currentUser().accessToken()).isEqualTo("jwt-changed");
    }

    @Test
    void checksThePasswordPolicyBeforeCallingTheServer() {
        service.login("1712345675", "secret");

        assertThatThrownBy(() -> service.changePassword("secret", "corta1A")).isInstanceOf(WeakPasswordException.class);
        assertThat(authApi.calls).doesNotContain("password:jwt-1");
    }

    @Test
    void logoutEndsTheSessionHereAndOnTheServer() {
        service.login("1712345675", "secret");

        service.logout();

        assertThatThrownBy(service::currentUser).isInstanceOf(NotSignedInException.class);
        assertThat(authApi.calls).contains("logout:jwt-1");
    }

    @Test
    void logoutWorksWithoutConnection() {
        service.login("1712345675", "secret");
        authApi.failure = new ConnectionException("down", null);

        service.logout();

        assertThat(session.lastKnown()).isEmpty();
    }

    @Test
    void endLocallyTakesTheTokenAtOnceSoALaterSignInIsNotClosed() {
        service.login("1712345675", "secret");
        Runnable closeOnServer = service.endLocally();
        authApi.calls.clear();
        service.login("1712345675", "secret");

        closeOnServer.run();

        assertThat(session.current()).isPresent();
        assertThat(authApi.calls).containsExactly("login:1712345675", "logout:jwt-1");
    }
}
