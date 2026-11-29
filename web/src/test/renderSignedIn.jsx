import { render } from '@testing-library/react';
import { AuthProvider } from '../auth/AuthContext.jsx';
import { saveSession } from '../auth/session.js';

/** Renders a page inside the auth provider with a signed-in session. */
export function renderSignedIn(ui, roles = ['ADMINISTRATOR'], expiresAt = '2099-01-01T00:00:00Z') {
  saveSession({
    accessToken: 'token-123', expiresAt, sessionId: 's1', username: 'admin', roles,
    role: roles[0],
  });
  return render(<AuthProvider>{ui}</AuthProvider>);
}

export const heartbeatHandler = (url) => url.endsWith('/v1/auth/sessions/current/heartbeat') && { status: 204 };
