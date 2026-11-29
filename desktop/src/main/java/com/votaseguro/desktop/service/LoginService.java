package com.votaseguro.desktop.service;

import com.votaseguro.desktop.api.AuthApi;
import com.votaseguro.desktop.api.dto.LoginResponse;
import com.votaseguro.desktop.api.dto.TokenResponse;
import com.votaseguro.desktop.session.Session;
import java.util.Optional;

/**
 * Signs the officer in and out and changes the temporary password. Only accounts with the polling officer role
 * may use the desktop app, because it is the only vote entry point. A polling officer is also a voter, so the
 * account usually has both roles.
 */
public class LoginService {

    static final String REQUIRED_ROLE = "POLLING_OFFICER";

    private final AuthApi authApi;
    private final Session session;
    private final String deviceLabel;

    public LoginService(AuthApi authApi, Session session, String deviceLabel) {
        this.authApi = authApi;
        this.session = session;
        this.deviceLabel = deviceLabel;
    }

    /**
     * @throws RoleNotAllowedException when the account is not a polling officer; its new session is closed at
     *         once so it does not block a later sign in
     */
    public Session.Current login(String username, String password) {
        LoginResponse response = authApi.login(username.trim(), password, deviceLabel);
        if (!response.roles().contains(REQUIRED_ROLE)) {
            closeQuietly(response.accessToken());
            throw new RoleNotAllowedException(response.roles());
        }
        session.start(response.accessToken(), response.expiresAt(), response.username(), response.roles(),
                response.mustChangePassword());
        return session.current().orElseThrow(NotSignedInException::new);
    }

    /**
     * Replaces the temporary password. The service answers with a new token for the same session.
     */
    public void changePassword(String currentPassword, String newPassword) {
        Session.Current current = currentUser();
        PasswordRules.check(newPassword, current.username());
        TokenResponse token = authApi.changePassword(current.accessToken(), currentPassword, newPassword);
        session.replaceToken(token.accessToken(), token.expiresAt(), false);
    }

    /**
     * Ends the session here and tells the auth service, so the officer can sign in again right away (on this
     * or another computer). A network problem is ignored: the service ends the session after 5 minutes without
     * heartbeat.
     */
    public void logout() {
        endLocally().run();
    }

    /**
     * Ends the session here at once and returns the call that closes it on the auth service, so the screen can
     * run that call in the background. The token is taken now, so a new sign in started meanwhile is not closed.
     */
    public Runnable endLocally() {
        Optional<Session.Current> current = session.lastKnown();
        session.end();
        return () -> current.ifPresent(value -> closeQuietly(value.accessToken()));
    }

    public Session.Current currentUser() {
        return session.current().orElseThrow(NotSignedInException::new);
    }

    private void closeQuietly(String token) {
        try {
            authApi.logout(token);
        } catch (RuntimeException ignored) {
            // Expired token or no connection: the session ends by itself after the idle timeout.
        }
    }
}
