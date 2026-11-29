package com.votaseguro.auth.application.port.in;

import com.votaseguro.auth.domain.model.Role;
import com.votaseguro.auth.domain.model.UserAccount;
import com.votaseguro.auth.domain.model.UserSession;
import java.util.List;
import java.util.Set;

/**
 * Inbound port for administrators: voter accounts, roles, status and sessions.
 */
public interface AdministerAccountsUseCase {

    /**
     * Creates a VOTER account with a temporary password and publishes the welcome event.
     */
    UserAccount createVoterAccount(CreateVoterAccountCommand command, String transactionId, String requestedBy);

    AccountDetails getAccount(String username);

    /** Replaces the assignable roles; VOTER is always kept. Open sessions end so the new roles apply. */
    UserAccount changeRoles(String username, Set<Role> roles, String transactionId, String requestedBy);

    /** Keeps the name and e-mail in line with the voter registry; the welcome e-mail uses them. */
    UserAccount updateProfile(String username, String fullName, String email, String transactionId,
                              String requestedBy);

    /** Activates or deactivates an account; deactivation ends its open sessions. */
    UserAccount changeStatus(String username, boolean active, String transactionId, String requestedBy);

    /** Ends every open session of the account, for example when a computer was left signed in. */
    int endSessions(String username, String transactionId, String requestedBy);

    /** Issues a new temporary password and publishes the welcome event again. */
    UserAccount resendWelcome(String username, String transactionId, String requestedBy);

    record CreateVoterAccountCommand(String username, String fullName, String email) {
    }

    record AccountDetails(UserAccount account, List<UserSession> openSessions) {
    }
}
