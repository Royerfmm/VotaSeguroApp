package com.votaseguro.desktop.ui;

import com.votaseguro.desktop.i18n.Messages;
import com.votaseguro.desktop.service.LoginService;
import com.votaseguro.desktop.session.Session;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Sign-in screen for polling station officers (miembros de mesa).
 */
public class LoginView {

    private final LoginService loginService;
    private final Consumer<Session.Current> onSignedIn;
    private final StackPane root = new StackPane();
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final Button submitButton = new Button(Messages.get("login.submit"));
    private final Label errorLabel = Banners.create("error");
    private final Label noticeLabel = Banners.create("warning");

    /**
     * @param notice optional message shown above the form, for example after the session ended
     */
    public LoginView(LoginService loginService, Consumer<Session.Current> onSignedIn, String notice) {
        this.loginService = loginService;
        this.onSignedIn = onSignedIn;
        build();
        if (notice != null) {
            Banners.show(noticeLabel, "warning", notice);
        }
    }

    public Parent root() {
        return root;
    }

    private void build() {
        Label title = new Label(Messages.get("login.heading"));
        title.getStyleClass().add("title");
        Label subtitle = new Label(Messages.get("login.subheading"));
        subtitle.getStyleClass().add("muted");

        Label usernameLabel = new Label(Messages.get("login.username"));
        usernameLabel.setLabelFor(usernameField);
        usernameField.setId("username");
        usernameField.setPromptText(Messages.get("login.usernamePrompt"));
        Label passwordLabel = new Label(Messages.get("login.password"));
        passwordLabel.setLabelFor(passwordField);
        passwordField.setId("password");
        noticeLabel.setId("login-notice");

        submitButton.setId("login-submit");
        submitButton.setDefaultButton(true);
        submitButton.setMaxWidth(Double.MAX_VALUE);
        submitButton.setOnAction(event -> submit());

        Label help = new Label(Messages.get("login.help"));
        help.getStyleClass().add("muted");
        help.setWrapText(true);

        VBox card = new VBox(8, title, subtitle, noticeLabel, usernameLabel, usernameField, passwordLabel,
                passwordField, errorLabel, submitButton, help);
        card.getStyleClass().add("card");
        card.setMaxWidth(400);
        card.setMaxHeight(VBox.USE_PREF_SIZE);
        root.getChildren().add(card);
        root.setAlignment(Pos.CENTER);
        root.getStyleClass().add("background");
    }

    private void submit() {
        if (usernameField.getText().isBlank() || passwordField.getText().isEmpty()) {
            return;
        }
        setBusy(true);
        Banners.hide(errorLabel);
        Banners.hide(noticeLabel);
        BackgroundTask.run(
                () -> loginService.login(usernameField.getText(), passwordField.getText()),
                onSignedIn,
                error -> {
                    setBusy(false);
                    passwordField.clear();
                    Banners.show(errorLabel, "error", ErrorTranslator.toMessage(error));
                });
    }

    private void setBusy(boolean busy) {
        submitButton.setDisable(busy);
        submitButton.setText(Messages.get(busy ? "login.submitting" : "login.submit"));
    }
}
