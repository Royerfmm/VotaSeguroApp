package com.votaseguro.desktop.ui;

import com.votaseguro.desktop.i18n.Messages;
import javafx.geometry.Pos;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Header with the app name, the signed-in officer and the sign-out link.
 */
final class TopBar {

    private TopBar() {
    }

    static HBox create(String username, Runnable onSignOut) {
        Label appName = new Label(Messages.get("app.title"));
        appName.getStyleClass().add("topbar-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label officerLabel = new Label(Messages.get("topbar.officer", username));
        officerLabel.setId("officer-name");
        Label sessionLabel = new Label(Messages.get("topbar.session"));
        sessionLabel.setId("session-info");
        sessionLabel.getStyleClass().add("topbar-muted");
        Hyperlink signOut = new Hyperlink(Messages.get("topbar.signOut"));
        signOut.setId("sign-out");
        signOut.setOnAction(event -> onSignOut.run());
        HBox bar = new HBox(16, appName, spacer, officerLabel, sessionLabel, signOut);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("topbar");
        return bar;
    }
}
