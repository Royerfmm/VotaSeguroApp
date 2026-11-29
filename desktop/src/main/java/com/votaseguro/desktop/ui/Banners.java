package com.votaseguro.desktop.ui;

import javafx.scene.control.Label;

/**
 * Message labels that take no space while hidden.
 */
final class Banners {

    private Banners() {
    }

    static Label create(String styleClass) {
        Label label = new Label();
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        hide(label);
        return label;
    }

    static void show(Label label, String styleClass, String text) {
        label.getStyleClass().setAll("label", styleClass);
        label.setText(text);
        label.setVisible(true);
        label.setManaged(true);
    }

    static void hide(Label label) {
        label.setVisible(false);
        label.setManaged(false);
    }
}
