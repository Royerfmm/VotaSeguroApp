package com.votaseguro.auth.application.port.out;

import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.UserAccount;
import java.util.UUID;

/**
 * Outbound port that issues signed access tokens bound to a session.
 */
public interface TokenIssuerPort {

    AccessToken issue(UserAccount account, UUID sessionId, String transactionId);
}
