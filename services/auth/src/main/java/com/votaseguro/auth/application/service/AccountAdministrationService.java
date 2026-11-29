package com.votaseguro.auth.application.service;

import com.votaseguro.auth.application.port.in.AdministerAccountsUseCase;
import com.votaseguro.auth.application.port.out.AccountEventPublisherPort;
import com.votaseguro.auth.application.port.out.AccountEventPublisherPort.EventPublicationException;
import com.votaseguro.auth.application.port.out.AccountEventPublisherPort.VoterAccountCreated;
import com.votaseguro.auth.application.port.out.PasswordGeneratorPort;
import com.votaseguro.auth.application.port.out.PasswordHasherPort;
import com.votaseguro.auth.application.port.out.SessionRepositoryPort;
import com.votaseguro.auth.application.port.out.TransactionLogPort;
import com.votaseguro.auth.application.port.out.UserAccountRepositoryPort;
import com.votaseguro.auth.domain.exception.AccountNotFoundException;
import com.votaseguro.auth.domain.exception.DuplicateAccountException;
import com.votaseguro.auth.domain.exception.InvalidRoleAssignmentException;
import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.SessionEndReason;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.UserSession;
import com.votaseguro.auth.domain.model.WelcomeStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Administration use cases: voter account creation with a temporary password, roles, status and sessions.
 */
public class AccountAdministrationService implements AdministerAccountsUseCase {

    private static final Logger log = LoggerFactory.getLogger(AccountAdministrationService.class);

    /** Roles an administrator can switch from the voter detail page. */
    static final Set<Role> ASSIGNABLE_ROLES = EnumSet.of(Role.VOTER, Role.POLLING_OFFICER);

    private final UserAccountRepositoryPort accounts;
    private final SessionRepositoryPort sessions;
    private final PasswordHasherPort passwordHasher;
    private final PasswordGeneratorPort passwordGenerator;
    private final AccountEventPublisherPort eventPublisher;
    private final TransactionLogPort transactionLog;
    private final Clock clock;

    public AccountAdministrationService(UserAccountRepositoryPort accounts, SessionRepositoryPort sessions,
                                        PasswordHasherPort passwordHasher, PasswordGeneratorPort passwordGenerator,
                                        AccountEventPublisherPort eventPublisher, TransactionLogPort transactionLog,
                                        Clock clock) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.passwordHasher = passwordHasher;
        this.passwordGenerator = passwordGenerator;
        this.eventPublisher = eventPublisher;
        this.transactionLog = transactionLog;
        this.clock = clock;
    }

    @Override
    public UserAccount createVoterAccount(CreateVoterAccountCommand command, String transactionId,
                                          String requestedBy) {
        if (accounts.existsByUsername(command.username())) {
            transactionLog.record(transactionId, "ACCOUNT_CREATE", "REJECTED", command.username());
            throw new DuplicateAccountException();
        }
        String temporaryPassword = passwordGenerator.generateTemporaryPassword();
        UserAccount account = new UserAccount(UUID.randomUUID(), command.username(),
                passwordHasher.hash(temporaryPassword), Set.of(Role.VOTER), true, command.email(),
                command.fullName(), true, WelcomeStatus.QUEUED);
        UserAccount saved = accounts.save(account);
        transactionLog.record(transactionId, "ACCOUNT_CREATE", "SUCCESS", saved.username());
        return publishWelcome(saved, temporaryPassword, transactionId);
    }

    @Override
    public AccountDetails getAccount(String username) {
        UserAccount account = require(username);
        return new AccountDetails(account, sessions.findOpenByAccount(account.id()));
    }

    @Override
    public UserAccount changeRoles(String username, Set<Role> roles, String transactionId, String requestedBy) {
        if (roles == null || !ASSIGNABLE_ROLES.containsAll(roles) || !roles.contains(Role.VOTER)) {
            throw new InvalidRoleAssignmentException();
        }
        UserAccount account = require(username);
        if (!ASSIGNABLE_ROLES.containsAll(account.roles())) {
            // Staff accounts (administrators, analysts, auditors) are not managed from the voter page.
            throw new InvalidRoleAssignmentException();
        }
        UserAccount saved = accounts.save(account.withRoles(roles));
        endOpenSessions(saved, SessionEndReason.ACCOUNT_CHANGED);
        transactionLog.record(transactionId, "ROLE_CHANGE", "SUCCESS", username + " " + roles);
        return saved;
    }

    @Override
    public UserAccount updateProfile(String username, String fullName, String email, String transactionId,
                                     String requestedBy) {
        UserAccount saved = accounts.save(require(username).withProfile(email, fullName));
        transactionLog.record(transactionId, "ACCOUNT_PROFILE_UPDATE", "SUCCESS", username);
        return saved;
    }

    @Override
    public UserAccount changeStatus(String username, boolean active, String transactionId, String requestedBy) {
        UserAccount saved = accounts.save(require(username).withActive(active));
        if (!active) {
            endOpenSessions(saved, SessionEndReason.ACCOUNT_CHANGED);
        }
        transactionLog.record(transactionId, active ? "ACCOUNT_ACTIVATE" : "ACCOUNT_DEACTIVATE", "SUCCESS",
                username);
        return saved;
    }

    @Override
    public int endSessions(String username, String transactionId, String requestedBy) {
        int ended = endOpenSessions(require(username), SessionEndReason.ADMIN);
        transactionLog.record(transactionId, "SESSION_END_ADMIN", "SUCCESS", username);
        return ended;
    }

    @Override
    public UserAccount resendWelcome(String username, String transactionId, String requestedBy) {
        UserAccount account = require(username);
        String temporaryPassword = passwordGenerator.generateTemporaryPassword();
        UserAccount saved = accounts.save(account.withPassword(passwordHasher.hash(temporaryPassword), true));
        endOpenSessions(saved, SessionEndReason.ACCOUNT_CHANGED);
        transactionLog.record(transactionId, "WELCOME_RESEND", "SUCCESS", username);
        return publishWelcome(saved, temporaryPassword, transactionId);
    }

    private UserAccount publishWelcome(UserAccount account, String temporaryPassword, String transactionId) {
        VoterAccountCreated event = new VoterAccountCreated(UUID.randomUUID(), clock.instant(), transactionId,
                account.username(), account.fullName(), account.email(), temporaryPassword);
        try {
            eventPublisher.publish(event);
            return accounts.save(account.withWelcomeStatus(WelcomeStatus.QUEUED));
        } catch (EventPublicationException ex) {
            log.warn("Welcome event for {} could not be published: {}", account.username(), ex.getMessage());
            transactionLog.record(transactionId, "WELCOME_PUBLISH", "FAILURE", account.username());
            return accounts.save(account.withWelcomeStatus(WelcomeStatus.FAILED));
        }
    }

    private int endOpenSessions(UserAccount account, SessionEndReason reason) {
        Instant now = clock.instant();
        List<UserSession> open = sessions.findOpenByAccount(account.id());
        open.forEach(session -> sessions.update(session.end(reason, now)));
        return open.size();
    }

    private UserAccount require(String username) {
        return accounts.findByUsername(username).orElseThrow(AccountNotFoundException::new);
    }
}
