package com.votaseguro.desktop.service;

import com.votaseguro.desktop.api.dto.BallotResponse;
import com.votaseguro.desktop.api.dto.VoterResponse;
import com.votaseguro.desktop.verification.IdentityVerification;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The "Realizar voto" flow: 1. verify the identity of the voter, 2. ballot (one candidate or blank per authority),
 * 3. confirmation. Recording the vote arrives with the voting service; for now the confirmation shows the choices.
 * Holds the state of the current voter; the screen only renders it.
 */
public class CastVoteWizard {

    public enum Step {
        IDENTITY,
        BALLOT,
        CONFIRMATION
    }

    private final IdentityVerificationService verificationService;
    private final BallotService ballotService;
    private Step step = Step.IDENTITY;
    private IdentityVerification verified;
    private BallotResponse ballot;
    /** Chosen candidate id per position id; a position without an entry is a blank vote. */
    private final Map<String, String> choices = new LinkedHashMap<>();

    public CastVoteWizard(IdentityVerificationService verificationService, BallotService ballotService) {
        this.verificationService = verificationService;
        this.ballotService = ballotService;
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

    /**
     * Loads the ballot of the open election (a network call: run it off the UI thread).
     *
     * @throws NoOpenElectionException when no election is open
     */
    public BallotResponse loadBallot() {
        requireStep(Step.BALLOT);
        BallotResponse loaded = ballotService.openBallot();
        synchronized (this) {
            ballot = loaded;
            choices.clear();
        }
        return loaded;
    }

    public synchronized Optional<BallotResponse> ballot() {
        return Optional.ofNullable(ballot);
    }

    /**
     * Marks one candidate for an authority, replacing the previous mark; a null candidate is a blank vote.
     *
     * @throws IllegalArgumentException when the candidate does not run for that authority
     */
    public synchronized void choose(String positionId, String candidateId) {
        requireStep(Step.BALLOT);
        if (ballot == null) {
            throw new IllegalStateException("The ballot is not loaded");
        }
        BallotResponse.Section section = ballot.section(positionId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown authority " + positionId));
        if (candidateId == null) {
            choices.remove(positionId);
            return;
        }
        section.option(candidateId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Candidate " + candidateId + " is not on " + positionId));
        choices.put(positionId, candidateId);
    }

    /** Chosen candidate per position; positions not in the map are blank. */
    public synchronized Map<String, String> choices() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(choices));
    }

    public synchronized void continueToConfirmation() {
        requireStep(Step.BALLOT);
        if (ballot == null) {
            throw new IllegalStateException("The ballot is not loaded");
        }
        step = Step.CONFIRMATION;
    }

    /** Back to the first step for the next voter, from any step. */
    public synchronized void nextVoter() {
        verificationService.clearPending();
        verified = null;
        ballot = null;
        choices.clear();
        step = Step.IDENTITY;
    }

    private synchronized void requireStep(Step expected) {
        if (step != expected) {
            throw new IllegalStateException("The wizard is at " + step + ", not " + expected);
        }
    }
}
