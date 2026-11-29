package com.votaseguro.desktop.service;

import com.votaseguro.desktop.api.dto.VoterResponse;
import com.votaseguro.desktop.session.Session;
import com.votaseguro.desktop.verification.IdentityVerification;
import com.votaseguro.desktop.verification.VerificationOutcome;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * First step of casting a vote: the officer looks up the voter by national id, compares the
 * registered data with the person at the table, and confirms or rejects the identity.
 * An inactive voter cannot be confirmed. Results are kept in memory for the current session only.
 */
public class IdentityVerificationService {

    private final VoterLookupService voterLookupService;
    private final Session session;
    private final Clock clock;
    private final List<IdentityVerification> history = new ArrayList<>();
    private VoterResponse pending;

    public IdentityVerificationService(VoterLookupService voterLookupService, Session session) {
        this(voterLookupService, session, Clock.systemUTC());
    }

    public IdentityVerificationService(VoterLookupService voterLookupService, Session session, Clock clock) {
        this.voterLookupService = voterLookupService;
        this.session = session;
        this.clock = clock;
    }

    /**
     * Looks up the voter and leaves them waiting for the officer's decision. A failed lookup
     * clears any voter that was waiting, so a decision never applies to the wrong person.
     */
    public VoterResponse lookUp(String nationalId) {
        clearPending();
        VoterResponse voter = voterLookupService.findByNationalId(nationalId);
        synchronized (this) {
            pending = voter;
        }
        return voter;
    }

    /**
     * @throws VoterInactiveException when the voter was deactivated; nothing is recorded
     */
    public synchronized IdentityVerification confirm() {
        if (pending != null && !pending.active()) {
            throw new VoterInactiveException(pending.nationalId());
        }
        return decide(VerificationOutcome.CONFIRMED);
    }

    public IdentityVerification reject() {
        return decide(VerificationOutcome.REJECTED);
    }

    public synchronized Optional<VoterResponse> pending() {
        return Optional.ofNullable(pending);
    }

    public synchronized List<IdentityVerification> history() {
        return List.copyOf(history);
    }

    public synchronized long count(VerificationOutcome outcome) {
        return history.stream().filter(verification -> verification.outcome() == outcome).count();
    }

    public synchronized void clearPending() {
        pending = null;
    }

    /**
     * Forgets everything, used when the officer signs out.
     */
    public synchronized void reset() {
        pending = null;
        history.clear();
    }

    private synchronized IdentityVerification decide(VerificationOutcome outcome) {
        if (pending == null) {
            throw new NoPendingVoterException();
        }
        Session.Current officer = session.current().orElseThrow(NotSignedInException::new);
        IdentityVerification verification = new IdentityVerification(pending.nationalId(), pending.fullName(),
                outcome, officer.username(), clock.instant());
        history.add(verification);
        pending = null;
        return verification;
    }
}
