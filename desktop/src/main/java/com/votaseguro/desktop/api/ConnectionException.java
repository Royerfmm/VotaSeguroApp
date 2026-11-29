package com.votaseguro.desktop.api;

/**
 * The service could not be reached (network down, wrong URL, service stopped).
 */
public class ConnectionException extends RuntimeException {

    public ConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
