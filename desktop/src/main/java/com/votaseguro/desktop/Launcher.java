package com.votaseguro.desktop;

import javafx.application.Application;

/**
 * Entry point. A plain class (not a JavaFX Application) is required so the packaged jar can start
 * JavaFX from the classpath.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(DesktopApplication.class, args);
    }
}
