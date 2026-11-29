package com.votaseguro.auth.domain.model;

public enum SessionEndReason {
    /** The user signed out. */
    LOGOUT,
    /** No heartbeat arrived within the idle timeout (the app was closed or the computer stopped). */
    IDLE,
    /** An administrator closed the session from the web console. */
    ADMIN,
    /** The account changed (roles or status), so the user must sign in again. */
    ACCOUNT_CHANGED
}
