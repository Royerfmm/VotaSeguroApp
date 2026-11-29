package com.votaseguro.voterregistry.application.service;

import com.votaseguro.voterregistry.application.port.in.ProvisionAccountsUseCase;
import com.votaseguro.voterregistry.application.port.out.AccountServicePort;
import com.votaseguro.voterregistry.application.port.out.AccountServicePort.CreationResult;
import com.votaseguro.voterregistry.application.port.out.TransactionLogPort;
import com.votaseguro.voterregistry.application.port.out.VoterRepositoryPort;
import com.votaseguro.voterregistry.domain.exception.ExternalServiceUnavailableException;
import com.votaseguro.voterregistry.domain.exception.VoterNotFoundException;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.NationalId;
import com.votaseguro.voterregistry.domain.model.Voter;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Creates the login account of a voter in the auth service and records the outcome in the voter's account
 * status. A failure never undoes the registration: the voter stays with status FAILED and can be retried.
 * Bulk work runs on the given executor, which carries the administrator's security context.
 */
public class AccountProvisioner implements ProvisionAccountsUseCase {

    private static final Logger log = LoggerFactory.getLogger(AccountProvisioner.class);

    /** Largest batch queued by one bulk retry; matches the import limit. */
    static final int MAX_BATCH = 5000;

    private final VoterRepositoryPort voters;
    private final AccountServicePort accountService;
    private final TransactionLogPort transactionLog;
    private final Executor executor;
    private final Clock clock;

    public AccountProvisioner(VoterRepositoryPort voters, AccountServicePort accountService,
                              TransactionLogPort transactionLog, Executor executor, Clock clock) {
        this.voters = voters;
        this.accountService = accountService;
        this.transactionLog = transactionLog;
        this.executor = executor;
        this.clock = clock;
    }

    /** Creates the account now and returns the voter with the new account status. */
    Voter provision(Voter voter, String transactionId) {
        AccountStatus status;
        try {
            CreationResult result = accountService.createVoterAccount(voter.nationalId().value(), voter.fullName(),
                    voter.contact().email(), transactionId);
            status = result == CreationResult.REJECTED ? AccountStatus.FAILED : AccountStatus.CREATED;
        } catch (ExternalServiceUnavailableException ex) {
            log.warn("Account for voter {} could not be created: {} ({})", voter.nationalId(), ex.getMessage(),
                    ex.getCause() == null ? "no cause" : ex.getCause().toString());
            status = AccountStatus.FAILED;
        }
        transactionLog.record(transactionId, "ACCOUNT_REQUEST", status == AccountStatus.CREATED ? "SUCCESS"
                : "FAILURE", voter.nationalId().value(), "system");
        return voters.save(voter.withAccountStatus(status, clock.instant()));
    }

    /** Queues the account creation of many voters; returns at once. */
    void provisionLater(List<NationalId> nationalIds, String transactionId) {
        for (NationalId nationalId : nationalIds) {
            executor.execute(() -> {
                try {
                    voters.findByNationalId(nationalId)
                            .filter(voter -> voter.accountStatus() != AccountStatus.CREATED)
                            .ifPresent(voter -> provision(voter, transactionId));
                } catch (RuntimeException ex) {
                    log.error("Account provisioning for voter {} stopped: {}", nationalId, ex.getMessage());
                }
            });
        }
    }

    @Override
    public Voter retryAccount(String nationalId, String transactionId, String requestedBy) {
        Voter voter = voters.findByNationalId(new NationalId(nationalId)).orElseThrow(VoterNotFoundException::new);
        if (voter.accountStatus() == AccountStatus.CREATED) {
            return voter;
        }
        return provision(voter, transactionId);
    }

    @Override
    public int retryPendingAccounts(String transactionId, String requestedBy) {
        List<NationalId> pending = voters.findNationalIdsByAccountStatus(
                EnumSet.of(AccountStatus.PENDING, AccountStatus.FAILED), MAX_BATCH);
        provisionLater(pending, transactionId);
        transactionLog.record(transactionId, "ACCOUNT_RETRY_BULK", "QUEUED", String.valueOf(pending.size()),
                requestedBy);
        return pending.size();
    }
}
