package com.votaseguro.desktop.ui;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.ConnectionException;
import com.votaseguro.desktop.i18n.Messages;
import com.votaseguro.desktop.service.InvalidNationalIdException;
import com.votaseguro.desktop.service.NotSignedInException;
import com.votaseguro.desktop.service.RoleNotAllowedException;
import com.votaseguro.desktop.service.VoterInactiveException;
import com.votaseguro.desktop.service.WeakPasswordException;

/**
 * Turns any error into a Spanish message. API errors are translated by their stable code;
 * the English detail sent by the server is never shown to the user.
 */
public final class ErrorTranslator {

    private ErrorTranslator() {
    }

    public static String toMessage(Throwable error) {
        if (error instanceof ApiException api) {
            String message = translateApiError(api);
            return api.transactionId() == null
                    ? message
                    : message + "\n" + Messages.get("error.transactionId", api.transactionId());
        }
        if (error instanceof ConnectionException) {
            return Messages.get("error.connection");
        }
        if (error instanceof RoleNotAllowedException) {
            return Messages.get("login.roleNotAllowed");
        }
        if (error instanceof InvalidNationalIdException) {
            return Messages.get("verify.invalidNationalId");
        }
        if (error instanceof WeakPasswordException) {
            return Messages.get("error.code.WEAK_PASSWORD");
        }
        if (error instanceof VoterInactiveException) {
            return Messages.get("verify.inactive");
        }
        if (error instanceof NotSignedInException) {
            return Messages.get("error.status.401");
        }
        return Messages.get("error.unexpected");
    }

    private static String translateApiError(ApiException error) {
        if (error.code() != null && Messages.contains("error.code." + error.code())) {
            return Messages.get("error.code." + error.code());
        }
        if (Messages.contains("error.status." + error.status())) {
            return Messages.get("error.status." + error.status());
        }
        return error.status() >= 500 ? Messages.get("error.status.500") : Messages.get("error.unexpected");
    }
}
