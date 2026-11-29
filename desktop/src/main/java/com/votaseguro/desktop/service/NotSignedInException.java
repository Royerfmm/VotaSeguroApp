package com.votaseguro.desktop.service;

public class NotSignedInException extends RuntimeException {

    public NotSignedInException() {
        super("No active session");
    }
}
