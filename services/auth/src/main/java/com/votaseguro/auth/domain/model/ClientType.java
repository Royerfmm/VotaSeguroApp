package com.votaseguro.auth.domain.model;

/**
 * The application a session was opened from. One active session is allowed per account and client type,
 * so a polling officer can use the desktop app and, as a voter, the mobile app, but never two desktops.
 */
public enum ClientType {
    WEB,
    DESKTOP,
    MOBILE
}
