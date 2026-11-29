package com.votaseguro.desktop.service;

/**
 * Same password policy as the auth service, checked before sending so the officer gets the message at once:
 * at least 10 characters with upper case, lower case and a digit, and different from the username.
 */
public final class PasswordRules {

    static final int MIN_LENGTH = 10;

    private PasswordRules() {
    }

    public static void check(String password, String username) {
        if (password == null || password.length() < MIN_LENGTH
                || password.chars().noneMatch(Character::isUpperCase)
                || password.chars().noneMatch(Character::isLowerCase)
                || password.chars().noneMatch(Character::isDigit)
                || password.equalsIgnoreCase(username)) {
            throw new WeakPasswordException();
        }
    }
}
