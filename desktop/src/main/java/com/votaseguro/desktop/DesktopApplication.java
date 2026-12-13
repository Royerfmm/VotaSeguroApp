package com.votaseguro.desktop;

import com.votaseguro.desktop.api.ApiClient;
import com.votaseguro.desktop.api.AuthApi;
import com.votaseguro.desktop.api.ElectionApi;
import com.votaseguro.desktop.api.VoterRegistryApi;
import com.votaseguro.desktop.config.AppConfig;
import com.votaseguro.desktop.config.DeviceLabel;
import com.votaseguro.desktop.i18n.Messages;
import com.votaseguro.desktop.service.BallotService;
import com.votaseguro.desktop.service.CastVoteWizard;
import com.votaseguro.desktop.service.IdentityVerificationService;
import com.votaseguro.desktop.service.LoginService;
import com.votaseguro.desktop.service.SessionKeeper;
import com.votaseguro.desktop.service.VoterLookupService;
import com.votaseguro.desktop.session.Session;
import com.votaseguro.desktop.ui.CastVoteView;
import com.votaseguro.desktop.ui.ChangePasswordView;
import com.votaseguro.desktop.ui.LoginView;
import java.util.Objects;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Builds the object graph and switches between the login, password change and polling station screens.
 * While an officer is signed in, the session keeper sends the heartbeat and renews the token.
 */
public class DesktopApplication extends Application {

    private Stage stage;
    private LoginService loginService;
    private IdentityVerificationService verificationService;
    private CastVoteWizard wizard;
    private SessionKeeper sessionKeeper;

    @Override
    public void start(Stage primaryStage) {
        AppConfig config = AppConfig.fromEnvironment();
        ApiClient apiClient = new ApiClient();
        Session session = new Session();
        AuthApi authApi = new AuthApi(apiClient, config.apiUrl());
        loginService = new LoginService(authApi, session, DeviceLabel.current());
        VoterLookupService voterLookupService = new VoterLookupService(
                new VoterRegistryApi(apiClient, config.apiUrl()), session);
        verificationService = new IdentityVerificationService(voterLookupService, session);
        BallotService ballotService = new BallotService(new ElectionApi(apiClient, config.apiUrl()), session);
        wizard = new CastVoteWizard(verificationService, ballotService);
        sessionKeeper = new SessionKeeper(authApi, session,
                () -> Platform.runLater(() -> signOut(Messages.get("login.sessionEnded"))));

        stage = primaryStage;
        stage.setTitle(Messages.get("app.title"));
        stage.setMinWidth(860);
        stage.setMinHeight(560);
        showLogin(null);
        stage.show();
    }

    /**
     * Closing the window signs out, so the officer can open the app again (here or on another computer) without
     * waiting for the session to end by inactivity.
     */
    @Override
    public void stop() {
        sessionKeeper.stop();
        loginService.logout();
    }

    private void showLogin(String notice) {
        show(new LoginView(loginService, current -> {
            sessionKeeper.start();
            if (current.mustChangePassword()) {
                showChangePassword();
            } else {
                showPollingStation();
            }
        }, notice).root());
    }

    private void showChangePassword() {
        show(new ChangePasswordView(loginService, this::showPollingStation, () -> signOut(null)).root());
    }

    private void showPollingStation() {
        wizard.nextVoter();
        Runnable onEnded = () -> signOut(Messages.get("login.sessionEnded"));
        show(new CastVoteView(wizard, verificationService, loginService.currentUser().username(),
                () -> signOut(null), onEnded).root());
    }

    /**
     * Ends the session and forgets this officer's verifications, so the next officer starts clean. The call to
     * the auth service runs in the background so the window does not wait for the network.
     *
     * @param notice message for the login screen, or null for a normal sign-out
     */
    private void signOut(String notice) {
        sessionKeeper.stop();
        verificationService.reset();
        wizard.nextVoter();
        Thread logout = new Thread(loginService.endLocally(), "votaseguro-logout");
        logout.setDaemon(true);
        logout.start();
        showLogin(notice);
    }

    private void show(Parent root) {
        Scene scene = new Scene(root, 980, 620);
        scene.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("/ui/styles.css")).toExternalForm());
        stage.setScene(scene);
    }
}
