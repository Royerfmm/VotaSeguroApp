package com.votaseguro.auth.application.port.in;

import com.votaseguro.auth.domain.model.AccessToken;
import java.util.UUID;

/**
 * Inbound port: the signed-in user replaces their password. The current session stays open and a new token
 * is returned, because the previous one may carry the "password change required" flag.
 */
public interface ChangePasswordUseCase {

    AccessToken changePassword(UUID accountId, UUID sessionId, String currentPassword, String newPassword,
                               String transactionId);
}
