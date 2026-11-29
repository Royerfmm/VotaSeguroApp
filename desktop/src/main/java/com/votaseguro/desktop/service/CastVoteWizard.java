package com.votaseguro.desktop.service;

import com.votaseguro.desktop.api.dto.VoterResponse;
import com.votaseguro.desktop.verification.IdentityVerification;
import java.util.Optional;

/**
 * The "Realizar voto" flow: 1. verify the identity of the voter, 2. ballot, 3. confirmation. The ballot and the
 * recording of the vote arrive with the election service; for now the flow stops at the
 * confirmation of the verified identity. Holds the state of the current voter; the screen only renders it.
 */
public class CastVoteWizard {

    public enum Step {
        IDENTITY,
        BALLOT,
        CONFIRMATION
    }

    private final IdentityVerificationService verificationService;
    private Step step = Step.IDENTITY;
    private IdentityVerification verified;

    public CastVoteWizard(IdentityVerificationService verificationService) {
        this.verificationService = verificationService;
    }

    public synchronized Step step() {
        return step;
    }

    /** The voter whose identity was confirmed, while the flow is past the first step. */
    public synchronized Optional<IdentityVerification> verified() {
        return Optional.ofNullable(verified);
    }

    public VoterResponse lookUp(String nationalId) {
        requireStep(Step.IDENTITY);
        return verificationService.lookUp(nationalId);
    }

    /**
     * The person matches the registered voter: go to the ballot.
     *
     * @throws VoterInactiveException when the voter cannot vote
     */
    public synchronized IdentityVerification confirmIdentity() {
        requireStep(Step.IDENTITY);
        verified = verificationService.confirm();
        step = Step.BALLOT;
        return verified;
    }

    /** The person does not match: record it and wait for the next voter. */
    public synchronized IdentityVerification rejectIdentity() {
        requireStep(Step.IDENTITY);
        return verificationService.reject();
    }

    public synchronized void continueToConfirmation() {
        requireStep(Step.BALLOT);
        step = Step.CONFIRMATION;
    }

    /** Back to the first step for the next voter, from any step. */
    public synchronized void nextVoter() {
        verificationService.clearPending();
        verified = null;
        step = Step.IDENTITY;
    }

    private void requireStep(Step expected) {
        if (step != expected) {
            throw new IllegalStateException("The wizard is at " + step + ", not " + expected);
        }
    }
}
