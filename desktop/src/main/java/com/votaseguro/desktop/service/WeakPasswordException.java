package com.votaseguro.desktop.service;

public class WeakPasswordException extends RuntimeException {

    public WeakPasswordException() {
        super("The new password does not meet the password policy");
    }
}
