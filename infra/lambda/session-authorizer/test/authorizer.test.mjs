import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHmac } from 'node:crypto';
import { createHandler, verifyJwt } from '../index.mjs';

const SECRET = 'test-secret-with-enough-length-for-hs256';
const NOW = 1_800_000_000_000;

function base64Url(value) {
  return Buffer.from(value).toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function sign(claims, { secret = SECRET, alg = 'HS256' } = {}) {
  const header = base64Url(JSON.stringify({ alg, typ: 'JWT' }));
  const payload = base64Url(JSON.stringify(claims));
  const signature = createHmac('sha256', secret).update(`${header}.${payload}`).digest();
  return `${header}.${payload}.${base64Url(signature)}`;
}

function validClaims(overrides = {}) {
  return {
    iss: 'votaseguro-auth',
    sub: 'user-1',
    username: 'admin',
    sid: 'session-1',
    pcr: false,
    exp: NOW / 1000 + 600,
    ...overrides,
  };
}

function handlerWith(fetchImpl, now = () => NOW) {
  return createHandler({
    getSecret: async () => SECRET,
    fetchImpl,
    now,
    sessionCheckUrl: 'http://auth.internal:8081/v1/auth/sessions/current',
  });
}

const request = (token) => ({ routeKey: 'ANY /v1/{proxy+}', headers: { authorization: `Bearer ${token}` } });
const answer = (status) => async () => ({ ok: status >= 200 && status < 300, status });

test('verifyJwt accepts a valid token and rejects tampering, expiry and other issuers', () => {
  const now = NOW / 1000;
  assert.equal(verifyJwt(sign(validClaims()), SECRET, now).sub, 'user-1');
  assert.equal(verifyJwt(sign(validClaims()), 'another-secret', now), null);
  assert.equal(verifyJwt(sign(validClaims({ exp: now - 1 })), SECRET, now), null);
  assert.equal(verifyJwt(sign(validClaims({ iss: 'someone-else' })), SECRET, now), null);
  assert.equal(verifyJwt(sign(validClaims(), { alg: 'none' }), SECRET, now), null);
  assert.equal(verifyJwt('not-a-token', SECRET, now), null);
});

test('allows a valid token whose session is active and passes the identity on', async () => {
  const result = await handlerWith(answer(200))(request(sign(validClaims())));
  assert.equal(result.isAuthorized, true);
  assert.deepEqual(result.context, { subject: 'user-1', username: 'admin', sessionId: 'session-1' });
});

test('denies a missing or invalid token without calling auth', async () => {
  let calls = 0;
  const handler = handlerWith(async () => { calls += 1; return { ok: true, status: 200 }; });
  assert.equal((await handler({ headers: {} })).isAuthorized, false);
  assert.equal((await handler(request(sign(validClaims(), { secret: 'wrong' })))).isAuthorized, false);
  assert.equal(calls, 0);
});

test('denies a token that still needs a password change or has no session', async () => {
  const handler = handlerWith(answer(200));
  assert.equal((await handler(request(sign(validClaims({ pcr: true }))))).isAuthorized, false);
  assert.equal((await handler(request(sign(validClaims({ sid: undefined }))))).isAuthorized, false);
});

test('denies when the session ended or auth cannot answer (fail closed)', async () => {
  assert.equal((await handlerWith(answer(401))(request(sign(validClaims())))).isAuthorized, false);
  assert.equal((await handlerWith(answer(503))(request(sign(validClaims())))).isAuthorized, false);
  const failing = handlerWith(async () => { throw new Error('connection refused'); });
  assert.equal((await failing(request(sign(validClaims())))).isAuthorized, false);
});

test('remembers an active session for ten seconds', async () => {
  let calls = 0;
  let clock = NOW;
  const handler = handlerWith(async () => { calls += 1; return { ok: true, status: 200 }; }, () => clock);
  const token = sign(validClaims());
  await handler(request(token));
  clock += 5_000;
  await handler(request(token));
  assert.equal(calls, 1);
  clock += 6_000;
  await handler(request(token));
  assert.equal(calls, 2);
});
