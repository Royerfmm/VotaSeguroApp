package com.votaseguro.voterregistry.application.port.out;

/**
 * Login accounts in the auth service. Calls are made with the administrator's token, so auth applies its own
 * permission rules. Implementations retry and use a circuit breaker; when auth cannot be reached they throw
 * {@link com.votaseguro.voterregistry.domain.exception.ExternalServiceUnavailableException}.
 */
public interface AccountServicePort {

    /** Creates the VOTER account (username = national id) and triggers the welcome e-mail. */
    CreationResult createVoterAccount(String nationalId, String fullName, String email, String transactionId);

    void updateProfile(String nationalId, String fullName, String email, String transactionId);

    void changeStatus(String nationalId, boolean active, String transactionId);

    enum CreationResult {
        CREATED,
        /** The account already existed, for example after a retry; it counts as created. */
        ALREADY_EXISTS,
        /** Auth answered but refused the request (for example invalid data); retrying will not help. */
        REJECTED
    }
}
