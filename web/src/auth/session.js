const STORAGE_KEY = 'votaseguro.session';
const HEARTBEAT_KEY = 'votaseguro.lastHeartbeat';
const CHANNEL_NAME = 'votaseguro.session';

/**
 * The session is shared by every tab of the browser: the auth service allows one web session per account,
 * so a second tab must reuse the first one instead of signing in again. It lives in localStorage and changes
 * are announced to the other tabs with a BroadcastChannel.
 */
export function saveSession(session) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
  broadcast({ type: 'login', session });
}

export function loadSession(now = Date.now()) {
  try {
    const session = JSON.parse(localStorage.getItem(STORAGE_KEY));
    if (!session?.accessToken || Date.parse(session.expiresAt) <= now) {
      removeSession();
      return null;
    }
    return session;
  } catch {
    removeSession();
    return null;
  }
}

/** Clears the session here and in the other tabs. */
export function clearSession(reason = 'logout') {
  removeSession();
  broadcast({ type: 'logout', reason });
}

function removeSession() {
  localStorage.removeItem(STORAGE_KEY);
  localStorage.removeItem(HEARTBEAT_KEY);
}

/**
 * Only one tab sends the heartbeat each minute: the first one that finds the last heartbeat old enough.
 */
export function claimHeartbeat(intervalMs, now = Date.now()) {
  const last = Number(localStorage.getItem(HEARTBEAT_KEY) ?? 0);
  if (now - last < intervalMs * 0.9) {
    return false;
  }
  localStorage.setItem(HEARTBEAT_KEY, String(now));
  return true;
}

let channel = null;

function getChannel() {
  if (channel === null && typeof BroadcastChannel !== 'undefined') {
    channel = new BroadcastChannel(CHANNEL_NAME);
  }
  return channel;
}

function broadcast(message) {
  getChannel()?.postMessage(message);
}

/** Calls the listener with {type: 'login', session} or {type: 'logout', reason} sent by other tabs. */
export function subscribeToSessionChanges(listener) {
  const current = getChannel();
  if (!current) {
    return () => {};
  }
  const handler = (event) => listener(event.data);
  current.addEventListener('message', handler);
  return () => current.removeEventListener('message', handler);
}
