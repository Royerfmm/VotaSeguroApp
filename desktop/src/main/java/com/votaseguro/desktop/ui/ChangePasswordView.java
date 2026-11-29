package com.votaseguro.desktop.ui;

import com.votaseguro.desktop.i18n.Messages;
import com.votaseguro.desktop.service.LoginService;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

/**
 * Shown right after signing in with the temporary password of the welcome e-mail. The officer must choose a
 * new password before using the polling station; the auth service rejects every other request until then.
 */
public class ChangePasswordView {

    private final LoginService loginService;
    private final Runnable onChanged;
    private final BorderPane root = new BorderPane();
    private final PasswordField currentField = new PasswordField();
    private final PasswordField newField = new PasswordField();
    private final PasswordField confirmField = new PasswordField();
    private final Button submitButton = new Button(Messages.get("password.submit"));
    private final Label errorLabel = Banners.create("error");

    public ChangePasswordView(LoginService loginService, Runnable onChanged, Runnable onSignOut) {
        this.loginService = loginService;
        this.onChanged = onChanged;
        root.getStyleClass().add("background");
        root.setTop(TopBar.create(loginService.currentUser().username(), onSignOut));
        root.setCenter(buildForm());
    }

    public Parent root() {
        return root;
    }

    private VBox buildForm() {
        Label title = new Label(Messages.get("password.heading"));
        title.getStyleClass().add("title");
        Label description = new Label(Messages.get("password.description"));
        description.getStyleClass().add("muted");
        description.setWrapText(true);
        Label rules = new Label(Messages.get("password.rules"));
        rules.getStyleClass().add("muted");
        rules.setWrapText(true);

        currentField.setId("current-password");
        newField.setId("new-password");
        confirmField.setId("confirm-password");
        submitButton.setId("change-password-submit");
        submitButton.setDefaultButton(true);
        submitButton.setMaxWidth(Double.MAX_VALUE);
        submitButton.setOnAction(event -> submit());

        VBox card = new VBox(8, title, description,
                label("password.current", currentField), currentField,
                label("password.new", newField), newField,
                label("password.confirm", confirmField), confirmField,
                rules, errorLabel, submitButton);
        card.getStyleClass().add("card");
        card.setMaxWidth(440);
        card.setMaxHeight(VBox.USE_PREF_SIZE);
        VBox wrapper = new VBox(card);
        wrapper.setAlignment(Pos.CENTER);
        return wrapper;
    }

    private static Label label(String key, PasswordField field) {
        Label label = new Label(Messages.get(key));
        label.setLabelFor(field);
        return label;
    }

    private void submit() {
        Banners.hide(errorLabel);
        if (currentField.getText().isEmpty() || newField.getText().isEmpty()) {
            return;
        }
        if (!newField.getText().equals(confirmField.getText())) {
            Banners.show(errorLabel, "error", Messages.get("password.mismatch"));
            return;
        }
        submitButton.setDisable(true);
        BackgroundTask.run(
                () -> {
                    loginService.changePassword(currentField.getText(), newField.getText());
                    return null;
                },
                ignored -> onChanged.run(),
                error -> {
                    submitButton.setDisable(false);
                    Banners.show(errorLabel, "error", ErrorTranslator.toMessage(error));
                });
    }
}
