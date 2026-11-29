package com.votaseguro.auth.application.port.out;

/**
 * Outbound port that hashes and verifies passwords, so the use cases never handle the hashing algorithm.
 */
public interface PasswordHasherPort {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String hash);
}
