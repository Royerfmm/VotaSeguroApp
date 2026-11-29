package com.votaseguro.auth.domain.model;

import com.votaseguro.auth.domain.exception.WeakPasswordException;

/**
 * Rules for passwords chosen by users: at least 10 characters with an uppercase letter, a lowercase letter
 * and a digit, and different from the username.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicy() {
    }

    public static void check(String password, String username) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH
                || password.chars().noneMatch(Character::isUpperCase)
                || password.chars().noneMatch(Character::isLowerCase)
                || password.chars().noneMatch(Character::isDigit)
                || password.equalsIgnoreCase(username)) {
            throw new WeakPasswordException();
        }
    }
}
