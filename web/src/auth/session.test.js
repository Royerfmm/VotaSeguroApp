import { describe, expect, it } from 'vitest';
import { claimHeartbeat, clearSession, loadSession, saveSession } from './session.js';

describe('session storage', () => {
  it('returns a session that has not expired', () => {
    saveSession({ accessToken: 'token', expiresAt: '2099-01-01T00:00:00Z', username: 'admin', roles: ['ADMINISTRATOR'] });
    expect(loadSession()).toMatchObject({ username: 'admin' });
  });

  it('keeps the session in localStorage so every tab shares it', () => {
    saveSession({ accessToken: 'token', expiresAt: '2099-01-01T00:00:00Z' });
    expect(localStorage.getItem('votaseguro.session')).toContain('token');
  });

  it('discards an expired session', () => {
    saveSession({ accessToken: 'token', expiresAt: '2000-01-01T00:00:00Z' });
    expect(loadSession()).toBeNull();
    expect(localStorage.length).toBe(0);
  });

  it('discards corrupted data', () => {
    localStorage.setItem('votaseguro.session', '{not json');
    expect(loadSession()).toBeNull();
  });

  it('clears the session', () => {
    saveSession({ accessToken: 'token', expiresAt: '2099-01-01T00:00:00Z' });
    clearSession();
    expect(loadSession()).toBeNull();
  });
});

describe('claimHeartbeat', () => {
  it('lets only one tab send the heartbeat in each interval', () => {
    expect(claimHeartbeat(60_000, 1_000_000)).toBe(true);
    expect(claimHeartbeat(60_000, 1_010_000)).toBe(false);
    expect(claimHeartbeat(60_000, 1_060_000)).toBe(true);
  });
});
