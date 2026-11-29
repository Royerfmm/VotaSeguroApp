package com.votaseguro.voterregistry.application.port.in;

import com.votaseguro.voterregistry.domain.model.Voter;

/**
 * Creation of the login accounts of voters in the auth service.
 */
public interface ProvisionAccountsUseCase {

    /** Tries again to create the account of one voter whose status is PENDING or FAILED. */
    Voter retryAccount(String nationalId, String transactionId, String requestedBy);

    /**
     * Queues every voter whose account is PENDING or FAILED (at most one import batch) and returns how many were
     * queued. The accounts are created in the background.
     */
    int retryPendingAccounts(String transactionId, String requestedBy);
}
