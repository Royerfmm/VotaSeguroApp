import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { heartbeat, login as loginRequest, logout as logoutRequest, refreshToken } from '../api/authApi.js';
import { onUnauthorized } from '../api/httpClient.js';
import { clearCatalogCache } from '../api/catalogApi.js';
import { config, WEB_ROLES } from '../config.js';
import { messages } from '../i18n/messages.js';
import { claimHeartbeat, clearSession, loadSession, saveSession, subscribeToSessionChanges } from './session.js';

const AuthContext = createContext(null);
const MAX_TIMEOUT_MS = 2_147_483_647;

export class RoleNotAllowedError extends Error {
  constructor(roles) {
    super(`Roles ${roles} are not allowed in the web console`);
    this.name = 'RoleNotAllowedError';
    this.userMessage = messages.login.roleNotAllowed;
    this.roles = roles;
  }
}

/** The role shown in the top bar and used for permissions when an account has several. */
export function primaryRole(roles) {
  return WEB_ROLES.find((role) => roles.includes(role)) ?? roles[0];
}

/**
 * Session of the web console, shared by all tabs. While signed in, one tab sends a heartbeat every minute so the
 * auth service keeps the session, and renews the token when it has less than five minutes left. When the session
 * ends (logout, closed by an administrator or expired) every
 * tab returns to the login page with the reason.
 */
export function AuthProvider({ children }) {
  const [session, setSession] = useState(() => loadSession());
  const [endReason, setEndReason] = useState(null);

  const finish = useCallback((reason) => {
    clearSession(reason);
    clearCatalogCache();
    setSession(null);
    setEndReason(reason === 'logout' ? null : reason);
  }, []);

  const login = useCallback(async (username, password) => {
    const result = await loginRequest(username, password);
    const roles = result.roles ?? [];
    if (!roles.some((role) => WEB_ROLES.includes(role))) {
      await logoutRequest(result.accessToken).catch(() => {});
      throw new RoleNotAllowedError(roles);
    }
    const newSession = {
      accessToken: result.accessToken,
      expiresAt: result.expiresAt,
      sessionId: result.sessionId,
      username: result.username,
      roles,
      role: primaryRole(roles),
    };
    saveSession(newSession);
    setEndReason(null);
    setSession(newSession);
  }, []);

  const logout = useCallback(async () => {
    const token = session?.accessToken;
    finish('logout');
    if (token) {
      await logoutRequest(token).catch(() => {});
    }
  }, [session, finish]);

  useEffect(() => subscribeToSessionChanges((message) => {
    if (message.type === 'login') {
      setSession(message.session);
      setEndReason(null);
    } else if (message.type === 'logout') {
      clearCatalogCache();
      setSession(null);
      setEndReason(message.reason === 'logout' ? null : message.reason);
    }
  }), []);

  useEffect(() => onUnauthorized(() => finish('ended')), [finish]);

  useEffect(() => {
    if (!session) {
      return undefined;
    }
    const expiresIn = Date.parse(session.expiresAt) - Date.now();
    // Browsers fire at once a delay above 2^31 - 1 ms, so the wait is capped (the token expires long before).
    const expiry = setTimeout(() => finish('expired'), Math.min(Math.max(expiresIn, 0), MAX_TIMEOUT_MS));
    const beat = () => {
      if (!claimHeartbeat(config.heartbeatIntervalMs)) {
        return;
      }
      // A 401 closes the session through onUnauthorized; a network problem is tried again next minute.
      if (Date.parse(session.expiresAt) - Date.now() < config.refreshBeforeExpiryMs) {
        refreshToken(session.accessToken).then((token) => {
          const renewed = { ...session, accessToken: token.accessToken, expiresAt: token.expiresAt };
          saveSession(renewed);
          setSession(renewed);
        }).catch(() => {});
      } else {
        heartbeat(session.accessToken).catch(() => {});
      }
    };
    beat();
    const timer = setInterval(beat, config.heartbeatIntervalMs);
    return () => {
      clearTimeout(expiry);
      clearInterval(timer);
    };
  }, [session, finish]);

  const value = useMemo(() => ({ session, endReason, login, logout }), [session, endReason, login, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}
