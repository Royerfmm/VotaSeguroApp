package com.votaseguro.auth.application.service;

import com.votaseguro.auth.application.port.in.ChangePasswordUseCase;
import com.votaseguro.auth.application.port.out.PasswordHasherPort;
import com.votaseguro.auth.application.port.out.TokenIssuerPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.exception.AccountNotFoundException;
import com.votaseguro.auth.domain.exception.InvalidCurrentPasswordException;
import com.votaseguro.auth.domain.exception.WeakPasswordException;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.PasswordPolicy;
import com.votaseguro.auth.domain.model.UserAccount;
import java.util.UUID;

/**
 * Replaces the password of the signed-in user after checking the current one and the password policy.
 */
public class ChangePasswordService implements ChangePasswordUseCase {

    private final UserAccountRepositoryPort accounts;
    private final PasswordHasherPort passwordHasher;
    private final TokenIssuerPort tokenIssuer;
    private final TransactionLogPort transactionLog;

    public ChangePasswordService(UserAccountRepositoryPort accounts, PasswordHasherPort passwordHasher,
                                 TokenIssuerPort tokenIssuer, TransactionLogPort transactionLog) {
        this.accounts = accounts;
        this.passwordHasher = passwordHasher;
        this.tokenIssuer = tokenIssuer;
        this.transactionLog = transactionLog;
    }

    @Override
    public AccessToken changePassword(UUID accountId, UUID sessionId, String currentPassword, String newPassword,
                                      String transactionId) {
        UserAccount account = accounts.findById(accountId).orElseThrow(AccountNotFoundException::new);
        if (!passwordHasher.matches(currentPassword, account.passwordHash())) {
            transactionLog.record(transactionId, "PASSWORD_CHANGE", "FAILURE", account.username());
            throw new InvalidCurrentPasswordException();
        }
        PasswordPolicy.check(newPassword, account.username());
        if (passwordHasher.matches(newPassword, account.passwordHash())) {
            // The new password must differ from the current (temporary) one.
            throw new WeakPasswordException();
        }
        UserAccount saved = accounts.save(account.withPassword(passwordHasher.hash(newPassword), false));
        transactionLog.record(transactionId, "PASSWORD_CHANGE", "SUCCESS", saved.username());
        return tokenIssuer.issue(saved, sessionId, transactionId);
    }
}
