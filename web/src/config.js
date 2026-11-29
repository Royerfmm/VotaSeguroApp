/**
 * The API gateway base URL. Set through VITE_API_URL at build time so each environment (local, QA, PROD)
 * points to its own gateway; the microservices are never called directly.
 */
export const config = {
  apiUrl: import.meta.env.VITE_API_URL ?? 'http://localhost:8080',
  /** The auth service ends a session after 5 minutes without heartbeat; the console sends one every minute. */
  heartbeatIntervalMs: 60_000,
  /** Tokens last 30 minutes; when less than this is left, the heartbeat asks for a new token instead. */
  refreshBeforeExpiryMs: 5 * 60_000,
};

/** Roles allowed to use the web console. */
export const WEB_ROLES = ['ADMINISTRATOR', 'ANALYST', 'AUDITOR'];
