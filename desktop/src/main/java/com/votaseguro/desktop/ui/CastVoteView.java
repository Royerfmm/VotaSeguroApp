package com.votaseguro.desktop.ui;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.dto.VoterResponse;
import com.votaseguro.desktop.i18n.Messages;
import com.votaseguro.desktop.service.CastVoteWizard;
import com.votaseguro.desktop.service.IdentityVerificationService;
import com.votaseguro.desktop.service.NotSignedInException;
import com.votaseguro.desktop.service.VoterInactiveException;
import com.votaseguro.desktop.verification.IdentityVerification;
import com.votaseguro.desktop.verification.VerificationOutcome;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Main screen of the polling station: the "Realizar voto" wizard. Step 1 verifies the identity of the voter,
 * step 2 is the ballot and step 3 confirms. The closing report is shown as an upcoming feature.
 */
public class CastVoteView {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CastVoteWizard wizard;
    private final IdentityVerificationService verificationService;
    private final Runnable onSessionEnded;
    private final BorderPane root = new BorderPane();
    private final Label[] stepLabels = new Label[CastVoteWizard.Step.values().length];
    private final VBox stepContent = new VBox(12);
    private final Label summaryLabel = new Label();
    private final Label outcomeLabel = Banners.create("success");

    public CastVoteView(CastVoteWizard wizard, IdentityVerificationService verificationService, String username,
                        Runnable onSignOut, Runnable onSessionEnded) {
        this.wizard = wizard;
        this.verificationService = verificationService;
        this.onSessionEnded = onSessionEnded;
        root.getStyleClass().add("background");
        root.setTop(TopBar.create(username, onSignOut));
        root.setLeft(buildMenu());
        root.setCenter(buildContent());
        render();
    }

    public Parent root() {
        return root;
    }

    private VBox buildMenu() {
        Label heading = new Label(Messages.get("menu.heading"));
        heading.getStyleClass().add("menu-heading");
        Button castVote = menuButton("menu-cast-vote", "menu.castVote");
        castVote.getStyleClass().add("menu-item-active");
        castVote.setOnAction(event -> {
            wizard.nextVoter();
            Banners.hide(outcomeLabel);
            render();
        });
        Button closingReport = menuButton("menu-closing-report", "menu.closingReport");
        closingReport.setDisable(true);
        Label comingSoon = new Label(Messages.get("menu.comingSoon"));
        comingSoon.getStyleClass().add("menu-note");
        comingSoon.setWrapText(true);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        summaryLabel.setId("verification-summary");
        summaryLabel.getStyleClass().add("menu-note");
        summaryLabel.setWrapText(true);
        updateSummary();

        VBox menu = new VBox(8, heading, castVote, closingReport, comingSoon, spacer, summaryLabel);
        menu.getStyleClass().add("menu");
        menu.setPrefWidth(210);
        return menu;
    }

    private static Button menuButton(String id, String key) {
        Button button = new Button(Messages.get(key));
        button.setId(id);
        button.getStyleClass().setAll("button", "menu-item");
        button.setMaxWidth(Double.MAX_VALUE);
        return button;
    }

    private VBox buildContent() {
        HBox steps = new HBox(8);
        steps.setId("wizard-steps");
        steps.setAlignment(Pos.CENTER_LEFT);
        CastVoteWizard.Step[] all = CastVoteWizard.Step.values();
        for (int index = 0; index < all.length; index++) {
            Label label = new Label(Messages.get("wizard.step", index + 1,
                    Messages.get("wizard.step." + all[index].name())));
            label.getStyleClass().add("wizard-step");
            stepLabels[index] = label;
            steps.getChildren().add(label);
            if (index < all.length - 1) {
                Label separator = new Label(">");
                separator.getStyleClass().add("muted");
                steps.getChildren().add(separator);
            }
        }
        outcomeLabel.setId("wizard-outcome");
        VBox card = new VBox(12, stepContent);
        card.getStyleClass().add("card");
        VBox content = new VBox(16, steps, outcomeLabel, card);
        content.setPadding(new Insets(24));
        content.setMaxWidth(760);
        BorderPane.setAlignment(content, Pos.TOP_CENTER);
        return content;
    }

    private void render() {
        CastVoteWizard.Step current = wizard.step();
        for (CastVoteWizard.Step step : CastVoteWizard.Step.values()) {
            Label label = stepLabels[step.ordinal()];
            label.getStyleClass().removeAll("wizard-step-active", "wizard-step-done");
            if (step == current) {
                label.getStyleClass().add("wizard-step-active");
            } else if (step.ordinal() < current.ordinal()) {
                label.getStyleClass().add("wizard-step-done");
            }
        }
        switch (current) {
            case IDENTITY -> renderIdentityStep();
            case BALLOT -> renderBallotStep();
            case CONFIRMATION -> renderConfirmationStep();
        }
        updateSummary();
    }

    // Step 1: identity verification

    private void renderIdentityStep() {
        Label heading = new Label(Messages.get("verify.heading"));
        heading.getStyleClass().add("title");
        Label description = new Label(Messages.get("verify.description"));
        description.getStyleClass().add("muted");
        description.setWrapText(true);

        TextField nationalIdField = new TextField();
        Label fieldLabel = new Label(Messages.get("verify.nationalId"));
        fieldLabel.setLabelFor(nationalIdField);
        nationalIdField.setId("national-id");
        nationalIdField.setPromptText(Messages.get("verify.prompt"));
        nationalIdField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue.matches("\\d{0,10}")) {
                nationalIdField.setText(oldValue);
            }
        });
        HBox.setHgrow(nationalIdField, Priority.ALWAYS);
        Button searchButton = new Button(Messages.get("verify.search"));
        searchButton.setId("search-submit");
        searchButton.setDefaultButton(true);
        HBox searchRow = new HBox(8, nationalIdField, searchButton);
        Label errorLabel = Banners.create("error");
        VBox voterBox = new VBox(12);
        showHint(voterBox);

        searchButton.setOnAction(event -> {
            String nationalId = nationalIdField.getText();
            if (nationalId.isBlank()) {
                return;
            }
            Banners.hide(errorLabel);
            Banners.hide(outcomeLabel);
            searchButton.setDisable(true);
            searchButton.setText(Messages.get("verify.searching"));
            BackgroundTask.run(
                    () -> wizard.lookUp(nationalId),
                    voter -> {
                        resetSearchButton(searchButton);
                        showVoter(voterBox, voter, nationalIdField);
                    },
                    error -> {
                        resetSearchButton(searchButton);
                        if (isSessionEnded(error)) {
                            onSessionEnded.run();
                            return;
                        }
                        showHint(voterBox);
                        Banners.show(errorLabel, "error", ErrorTranslator.toMessage(error));
                    });
        });

        stepContent.getChildren().setAll(heading, description, fieldLabel, searchRow, errorLabel, voterBox);
        Platform.runLater(nationalIdField::requestFocus);
    }

    private static void resetSearchButton(Button button) {
        button.setDisable(false);
        button.setText(Messages.get("verify.search"));
    }

    private void showHint(VBox voterBox) {
        verificationService.clearPending();
        Label hint = new Label(Messages.get("verify.empty"));
        hint.getStyleClass().add("muted");
        voterBox.getChildren().setAll(hint);
    }

    private void showVoter(VBox voterBox, VoterResponse voter, TextField nationalIdField) {
        Label heading = new Label(Messages.get("verify.voterHeading"));
        heading.getStyleClass().add("subtitle");
        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(8);
        addRow(grid, 0, "voter.nationalId", voter.nationalId(), "voter-national-id");
        addRow(grid, 1, "voter.fullName", voter.fullName(), "voter-full-name");
        addRow(grid, 2, "voter.birthDate", describeBirthDate(voter.birthDate()), "voter-birth-date");

        if (!voter.active()) {
            Label blocked = new Label(Messages.get("verify.inactive"));
            blocked.setId("voter-inactive");
            blocked.getStyleClass().add("error");
            blocked.setWrapText(true);
            Button next = new Button(Messages.get("wizard.nextVoter"));
            next.setId("next-voter");
            next.setOnAction(event -> {
                nationalIdField.clear();
                showHint(voterBox);
                nationalIdField.requestFocus();
            });
            voterBox.getChildren().setAll(heading, grid, blocked, next);
            return;
        }

        Label question = new Label(Messages.get("verify.question"));
        question.getStyleClass().add("field-label");
        Button confirm = new Button(Messages.get("verify.confirm"));
        confirm.setId("confirm-identity");
        confirm.setOnAction(event -> decide(VerificationOutcome.CONFIRMED));
        Button reject = new Button(Messages.get("verify.reject"));
        reject.setId("reject-identity");
        reject.getStyleClass().add("button-danger");
        reject.setOnAction(event -> decide(VerificationOutcome.REJECTED));
        voterBox.getChildren().setAll(heading, grid, question, new HBox(8, confirm, reject));
        Platform.runLater(confirm::requestFocus);
    }

    private static String describeBirthDate(LocalDate birthDate) {
        if (birthDate == null) {
            return "-";
        }
        int age = Period.between(birthDate, LocalDate.now()).getYears();
        return Messages.get("voter.birthDateValue", DATE_FORMAT.format(birthDate), age);
    }

    private void decide(VerificationOutcome outcome) {
        try {
            if (outcome == VerificationOutcome.CONFIRMED) {
                wizard.confirmIdentity();
            } else {
                IdentityVerification rejected = wizard.rejectIdentity();
                Banners.show(outcomeLabel, "warning", Messages.get("verify.rejected", rejected.nationalId()));
            }
        } catch (NotSignedInException ex) {
            onSessionEnded.run();
            return;
        } catch (VoterInactiveException ex) {
            Banners.show(outcomeLabel, "error", Messages.get("verify.inactive"));
        }
        render();
    }

    // Step 2: ballot

    private void renderBallotStep() {
        IdentityVerification verified = wizard.verified().orElseThrow();
        Label heading = new Label(Messages.get("ballot.heading"));
        heading.getStyleClass().add("title");
        Label voter = new Label(Messages.get("ballot.voter", verified.fullName(), verified.nationalId()));
        voter.setId("ballot-voter");
        voter.getStyleClass().add("subtitle");
        Label pending = new Label(Messages.get("ballot.pending"));
        pending.setId("ballot-pending");
        pending.getStyleClass().add("warning");
        pending.setWrapText(true);
        pending.setMaxWidth(Double.MAX_VALUE);

        Button next = new Button(Messages.get("ballot.continue"));
        next.setId("ballot-continue");
        next.setOnAction(event -> {
            wizard.continueToConfirmation();
            render();
        });
        Button cancel = new Button(Messages.get("ballot.cancel"));
        cancel.setId("ballot-cancel");
        cancel.getStyleClass().add("button-danger");
        cancel.setOnAction(event -> {
            wizard.nextVoter();
            Banners.show(outcomeLabel, "warning", Messages.get("ballot.cancelled", verified.nationalId()));
            render();
        });
        stepContent.getChildren().setAll(heading, voter, pending, new HBox(8, next, cancel));
        Platform.runLater(next::requestFocus);
    }

    // Step 3: confirmation

    private void renderConfirmationStep() {
        IdentityVerification verified = wizard.verified().orElseThrow();
        Label heading = new Label(Messages.get("confirmation.heading"));
        heading.getStyleClass().add("title");
        Label done = new Label(Messages.get("confirmation.identity", verified.fullName(), verified.nationalId()));
        done.setId("confirmation-identity");
        done.getStyleClass().add("success");
        done.setWrapText(true);
        done.setMaxWidth(Double.MAX_VALUE);
        Label pending = new Label(Messages.get("confirmation.pending"));
        pending.getStyleClass().add("muted");
        pending.setWrapText(true);
        Button next = new Button(Messages.get("wizard.nextVoter"));
        next.setId("next-voter");
        next.setDefaultButton(true);
        next.setOnAction(event -> {
            wizard.nextVoter();
            Banners.hide(outcomeLabel);
            render();
        });
        stepContent.getChildren().setAll(heading, done, pending, next);
        Platform.runLater(next::requestFocus);
    }

    private void updateSummary() {
        summaryLabel.setText(Messages.get("menu.summary",
                verificationService.count(VerificationOutcome.CONFIRMED),
                verificationService.count(VerificationOutcome.REJECTED)));
    }

    private static boolean isSessionEnded(Throwable error) {
        return error instanceof NotSignedInException
                || error instanceof ApiException api && api.status() == 401;
    }

    private static void addRow(GridPane grid, int row, String labelKey, String value, String id) {
        Label label = new Label(Messages.get(labelKey));
        label.getStyleClass().add("field-label");
        Label content = new Label(value);
        content.setId(id);
        content.getStyleClass().add("field-value");
        content.setWrapText(true);
        grid.addRow(row, label, content);
    }
}
