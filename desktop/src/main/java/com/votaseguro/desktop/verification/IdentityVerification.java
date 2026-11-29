package com.votaseguro.desktop.verification;

import java.time.Instant;

/**
 * One identity check made by an officer. Kept for the session so the end-of-day report can use it.
 */
public record IdentityVerification(String nationalId, String fullName, VerificationOutcome outcome,
                                   String officerUsername, Instant verifiedAt) {
}
