package com.votaseguro.desktop.config;

import java.net.URI;

/**
 * Location of the API gateway. Read from an environment variable so each environment (local, QA, PROD) points
 * to its own gateway without rebuilding the app. The app never calls the microservices directly.
 */
public record AppConfig(URI apiUrl) {

    static final String API_URL_VARIABLE = "VOTASEGURO_API_URL";

    public static AppConfig fromEnvironment() {
        String value = System.getenv(API_URL_VARIABLE);
        return new AppConfig(URI.create(value == null || value.isBlank() ? "http://localhost:8080" : value));
    }
}
