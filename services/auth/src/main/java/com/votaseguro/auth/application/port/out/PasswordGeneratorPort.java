package com.votaseguro.auth.application.port.out;

/**
 * Outbound port that creates random temporary passwords for new accounts.
 */
public interface PasswordGeneratorPort {

    String generateTemporaryPassword();
}
