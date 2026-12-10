import { config } from '../config.js';

/**
 * Error raised for any non-2xx response. Carries the RFC 9457 problem details returned by the services.
 */
export class ApiError extends Error {
  constructor(status, problem, transactionId) {
    super(problem?.detail ?? `Request failed with status ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.title = problem?.title;
    this.code = problem?.code;
    this.fields = problem?.fields ?? [];
    this.errors = problem?.errors ?? [];
    this.issues = problem?.issues ?? [];
    this.missingColumns = problem?.missingColumns ?? [];
    this.transactionId = transactionId;
  }
}

/**
 * Returns a random UUID v4. crypto.randomUUID only exists on HTTPS pages (or localhost), and the web app is served
 * over plain HTTP from S3 in QA and PROD, so the UUID is built from crypto.getRandomValues when it is missing.
 */
export function newTransactionId() {
  if (typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  const bytes = crypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const hex = Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

/** Listeners called when any request answers 401, so the app can close the session everywhere. */
const unauthorizedListeners = new Set();

export function onUnauthorized(listener) {
  unauthorizedListeners.add(listener);
  return () => unauthorizedListeners.delete(listener);
}

async function send(path, { method = 'GET', body, token, form } = {}) {
  const transactionId = newTransactionId();
  const headers = { Accept: 'application/json', 'X-Transaction-Id': transactionId };
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  const response = await fetch(`${config.apiUrl}${path}`, {
    method,
    headers,
    body: form ?? (body === undefined ? undefined : JSON.stringify(body)),
  });
  const responseTransactionId = response.headers.get('X-Transaction-Id') ?? transactionId;
  if (!response.ok) {
    const text = await response.text();
    let problem = null;
    try {
      problem = text ? JSON.parse(text) : null;
    } catch {
      problem = null;
    }
    const error = new ApiError(response.status, problem, responseTransactionId);
    if (response.status === 401 && token) {
      unauthorizedListeners.forEach((listener) => listener(error));
    }
    throw error;
  }
  return response;
}

/**
 * Sends a JSON request through the API gateway with a fresh X-Transaction-Id and, when given, the bearer token.
 * A multipart body can be sent with {@code form} (a FormData).
 */
export async function request(path, options = {}) {
  const response = await send(path, options);
  const text = await response.text();
  return text ? JSON.parse(text) : null;
}

/** Downloads a file and returns it with the name the server suggests. */
export async function download(path, options = {}) {
  const response = await send(path, options);
  const disposition = response.headers.get('Content-Disposition') ?? '';
  const match = /filename="?([^";]+)"?/i.exec(disposition);
  return { blob: await response.blob(), fileName: match ? match[1] : 'archivo' };
}
