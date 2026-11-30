import { describe, expect, it, vi } from 'vitest';
import { ApiError, newTransactionId, onUnauthorized, request } from './httpClient.js';
import { config } from '../config.js';
import { mockFetch } from '../test/fetchMock.js';

describe('request', () => {
  it('sends the bearer token, JSON body and a transaction id to the gateway', async () => {
    const fetchSpy = mockFetch(() => ({ status: 200, body: { ok: true } }));

    const data = await request('/v1/things', { method: 'POST', body: { a: 1 }, token: 'abc' });

    expect(data).toEqual({ ok: true });
    const [url, options] = fetchSpy.mock.calls[0];
    expect(url).toBe(`${config.apiUrl}/v1/things`);
    expect(options.headers.Authorization).toBe('Bearer abc');
    expect(options.headers['Content-Type']).toBe('application/json');
    expect(options.headers['X-Transaction-Id']).toMatch(/^[0-9a-f-]{36}$/);
    expect(options.body).toBe('{"a":1}');
  });

  it('sends a multipart form without a JSON content type', async () => {
    const fetchSpy = mockFetch(() => ({ status: 201, body: { id: 'i1' } }));
    const form = new FormData();
    form.append('file', new Blob(['a;b']), 'voters.csv');

    await request('/v1/voters/imports', { method: 'POST', form, token: 'abc' });

    const [, options] = fetchSpy.mock.calls[0];
    expect(options.body).toBe(form);
    expect(options.headers['Content-Type']).toBeUndefined();
  });

  it('turns problem responses into ApiError', async () => {
    mockFetch(() => ({
      status: 422,
      body: {
        code: 'UNDERAGE_VOTER', detail: 'The voter must be at least 16 years old',
        fields: ['birthDate'], issues: [{ field: 'birthDate', code: 'UNDERAGE_VOTER' }],
      },
    }));

    const error = await request('/v1/things').catch((err) => err);

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(422);
    expect(error.message).toBe('The voter must be at least 16 years old');
    expect(error.code).toBe('UNDERAGE_VOTER');
    expect(error.fields).toEqual(['birthDate']);
    expect(error.issues).toHaveLength(1);
    expect(error.transactionId).toBe('server-txn-0001');
  });

  it('notifies the listeners when an authenticated request answers 401', async () => {
    mockFetch(() => ({ status: 401, body: { code: 'SESSION_ENDED' } }));
    const listener = vi.fn();
    const unsubscribe = onUnauthorized(listener);

    await request('/v1/voters', { token: 'abc' }).catch(() => {});
    await request('/v1/auth/login', { method: 'POST', body: {} }).catch(() => {});
    unsubscribe();

    expect(listener).toHaveBeenCalledTimes(1);
  });
});

describe('newTransactionId', () => {
  it('builds a UUID v4 when crypto.randomUUID is missing on plain HTTP pages', () => {
    vi.spyOn(crypto, 'randomUUID', 'get').mockReturnValue(undefined);
    try {
      expect(newTransactionId()).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
    } finally {
      vi.restoreAllMocks();
    }
  });
});
