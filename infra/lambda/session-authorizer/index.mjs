// Lambda authorizer of the public API (Amazon API Gateway, HTTP API). It replaces the checks the api-gateway
// microservice made before routing a request:
//   1. the bearer token is a valid HS256 JWT issued by the auth service and not expired;
//   2. the token is bound to a session (claim "sid") and its temporary password was changed (claim "pcr");
//   3. the session is still active in the auth service (GET /v1/auth/sessions/current).
// API Gateway caches the answer for a few seconds per token, and this function also remembers active sessions
// for the same time, so busy screens do not call auth on every request. When auth cannot answer, access is
// denied (fail closed). Role checks stay in each microservice, which validates the token again.
import { createHmac, timingSafeEqual } from 'node:crypto';

const DEFAULT_ISSUER = 'votaseguro-auth';

/** Decodes a base64url string into a Buffer. */
function fromBase64Url(value) {
  return Buffer.from(value.replace(/-/g, '+').replace(/_/g, '/'), 'base64');
}

/**
 * Returns the claims of a valid token, or null when the token is malformed, not HS256, wrongly signed,
 * expired, not yet valid or issued by someone else.
 */
export function verifyJwt(token, secret, nowSeconds, issuer = DEFAULT_ISSUER) {
  const parts = typeof token === 'string' ? token.split('.') : [];
  if (parts.length !== 3) return null;
  let header;
  let claims;
  try {
    header = JSON.parse(fromBase64Url(parts[0]).toString('utf8'));
    claims = JSON.parse(fromBase64Url(parts[1]).toString('utf8'));
  } catch {
    return null;
  }
  if (header?.alg !== 'HS256' || typeof claims !== 'object' || claims === null) return null;

  const expected = createHmac('sha256', secret).update(`${parts[0]}.${parts[1]}`).digest();
  const actual = fromBase64Url(parts[2]);
  if (actual.length !== expected.length || !timingSafeEqual(actual, expected)) return null;

  if (typeof claims.exp !== 'number' || claims.exp <= nowSeconds) return null;
  if (typeof claims.nbf === 'number' && claims.nbf > nowSeconds) return null;
  if (claims.iss !== issuer) return null;
  return claims;
}

/** Reads the JWT signing key from Secrets Manager (once per Lambda instance). */
async function readSecretFromAws(secretId) {
  const { SecretsManagerClient, GetSecretValueCommand } = await import('@aws-sdk/client-secrets-manager');
  const client = new SecretsManagerClient({});
  const result = await client.send(new GetSecretValueCommand({ SecretId: secretId }));
  return result.SecretString;
}

/**
 * Builds the handler. The dependencies can be replaced in tests:
 *   getSecret()            -> JWT signing key
 *   fetchImpl(url, init)   -> HTTP client (global fetch)
 *   now()                  -> current time in milliseconds
 */
export function createHandler({
  getSecret,
  fetchImpl = globalThis.fetch,
  now = Date.now,
  sessionCheckUrl,
  issuer = DEFAULT_ISSUER,
  cacheMillis = 10_000,
  timeoutMillis = 2_000,
} = {}) {
  let secretPromise;
  const activeUntil = new Map();

  const secret = () => {
    secretPromise ??= Promise.resolve(getSecret()).catch((error) => {
      secretPromise = undefined;
      throw error;
    });
    return secretPromise;
  };

  async function sessionStatus(sessionId, token) {
    const current = now();
    if ((activeUntil.get(sessionId) ?? 0) > current) return 'ACTIVE';
    try {
      const response = await fetchImpl(sessionCheckUrl, {
        headers: { authorization: `Bearer ${token}` },
        signal: AbortSignal.timeout(timeoutMillis),
      });
      if (response.ok) {
        activeUntil.set(sessionId, current + cacheMillis);
        if (activeUntil.size > 100_000) {
          for (const [id, until] of activeUntil) if (until <= current) activeUntil.delete(id);
        }
        return 'ACTIVE';
      }
      activeUntil.delete(sessionId);
      return response.status === 401 ? 'ENDED' : 'UNKNOWN';
    } catch {
      return 'UNKNOWN';
    }
  }

  return async function handler(event) {
    const authorization = event?.headers?.authorization ?? '';
    const token = authorization.startsWith('Bearer ') ? authorization.slice(7).trim() : '';
    const claims = token ? verifyJwt(token, await secret(), Math.floor(now() / 1000), issuer) : null;

    let reason;
    if (!claims) reason = 'INVALID_TOKEN';
    else if (!claims.sid) reason = 'SESSION_ENDED';
    else if (claims.pcr === true) reason = 'PASSWORD_CHANGE_REQUIRED';
    else {
      const status = await sessionStatus(claims.sid, token);
      if (status === 'ENDED') reason = 'SESSION_ENDED';
      else if (status === 'UNKNOWN') reason = 'SESSION_CHECK_UNAVAILABLE';
    }

    if (reason) {
      console.log(JSON.stringify({ decision: 'deny', reason, routeKey: event?.routeKey }));
      return { isAuthorized: false };
    }
    return {
      isAuthorized: true,
      context: { subject: String(claims.sub ?? ''), username: String(claims.username ?? ''), sessionId: claims.sid },
    };
  };
}

export const handler = createHandler({
  getSecret: () => readSecretFromAws(process.env.JWT_SECRET_ID),
  sessionCheckUrl: process.env.SESSION_CHECK_URL,
  issuer: process.env.JWT_ISSUER ?? DEFAULT_ISSUER,
  cacheMillis: Number(process.env.SESSION_CACHE_SECONDS ?? 10) * 1000,
});
