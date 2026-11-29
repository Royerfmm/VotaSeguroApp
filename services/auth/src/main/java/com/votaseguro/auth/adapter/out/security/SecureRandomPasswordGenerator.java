package com.votaseguro.auth.adapter.out.security;

import com.votaseguro.auth.application.port.out.PasswordGeneratorPort;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Generates 12-character temporary passwords with uppercase, lowercase and digits. Characters that are easy to
 * confuse when read from an e-mail (0, O, 1, l, I) are left out.
 */
@Component
public class SecureRandomPasswordGenerator implements PasswordGeneratorPort {

    static final int LENGTH = 12;
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String ALL = UPPER + LOWER + DIGITS;

    private final SecureRandom random = new SecureRandom();

    @Override
    public String generateTemporaryPassword() {
        List<Character> characters = new ArrayList<>(LENGTH);
        characters.add(pick(UPPER));
        characters.add(pick(LOWER));
        characters.add(pick(DIGITS));
        while (characters.size() < LENGTH) {
            characters.add(pick(ALL));
        }
        Collections.shuffle(characters, random);
        StringBuilder password = new StringBuilder(LENGTH);
        characters.forEach(password::append);
        return password.toString();
    }

    private char pick(String alphabet) {
        return alphabet.charAt(random.nextInt(alphabet.length()));
    }
}
