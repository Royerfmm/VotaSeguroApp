package com.votaseguro.auth.application.port.out;

import com.votaseguro.auth.domain.model.Credentials;
import com.votaseguro.auth.domain.model.UserAccount;

/**
 * Outbound port that verifies credentials. The default adapter checks a local password hash;
 * MFA or external identity providers can be added as new adapters behind this interface.
 */
public interface AuthenticationProviderPort {

    /**
     * @return the authenticated account
     * @throws com.votaseguro.auth.domain.exception.InvalidCredentialsException if authentication fails
     */
    UserAccount authenticate(Credentials credentials);
}
