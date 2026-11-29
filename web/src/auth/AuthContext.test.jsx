import { screen, waitFor } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { useAuth } from './AuthContext.jsx';
import { loadSession } from './session.js';
import { mockFetch } from '../test/fetchMock.js';
import { renderSignedIn } from '../test/renderSignedIn.jsx';

function Token() {
  const { session } = useAuth();
  return <p>{session ? session.accessToken : 'signed out'}</p>;
}

describe('AuthProvider', () => {
  it('renews a token that is about to expire instead of sending a plain heartbeat', async () => {
    const fetchSpy = mockFetch((url) => url.endsWith('/v1/auth/sessions/current/refresh') && {
      body: { accessToken: 'token-renewed', tokenType: 'Bearer', expiresAt: '2099-01-01T00:00:00Z' },
    });
    renderSignedIn(<Token />, ['ADMINISTRATOR'], new Date(Date.now() + 2 * 60_000).toISOString());

    expect(await screen.findByText('token-renewed')).toBeInTheDocument();
    expect(loadSession().accessToken).toBe('token-renewed');
    expect(fetchSpy.mock.calls.some(([url]) => url.endsWith('/heartbeat'))).toBe(false);
  });

  it('signs out when the renewal answers that the session ended', async () => {
    mockFetch((url) => url.endsWith('/v1/auth/sessions/current/refresh') && {
      status: 401, body: { code: 'SESSION_ENDED' },
    });
    renderSignedIn(<Token />, ['ADMINISTRATOR'], new Date(Date.now() + 2 * 60_000).toISOString());

    await waitFor(() => expect(screen.getByText('signed out')).toBeInTheDocument());
  });
});
