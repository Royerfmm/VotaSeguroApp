package com.votaseguro.auth.application.port.in;

import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.UserSession;
import java.util.UUID;

/**
 * Inbound port for the life cycle of a session after login.
 */
public interface ManageSessionUseCase {

    /**
     * Returns the session when it is still active; ends it when the idle timeout has passed.
     *
     * @throws com.votaseguro.auth.domain.exception.SessionEndedException when the session is not active
     */
    UserSession requireActive(UUID sessionId);

    /** Records that the app is still open, which keeps the session from ending as idle. */
    void heartbeat(UUID sessionId);

    /**
     * Issues a new access token for the same active session and records a heartbeat. Apps call it shortly before
     * the token expires, so a session kept open all day never outlives its token (an expired token could not sign
     * out, and the next sign in would be rejected as a duplicate session).
     *
     * @throws com.votaseguro.auth.domain.exception.SessionEndedException when the session is not active or the
     *         account is inactive
     */
    AccessToken refresh(UUID accountId, UUID sessionId, String transactionId);

    void logout(UUID sessionId, String transactionId);
}
