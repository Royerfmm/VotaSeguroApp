import { vi } from 'vitest';

/**
 * Replaces global fetch with a router: each handler receives (url, options) and returns
 * { status, body } or undefined to fall through to the next handler.
 */
export function mockFetch(...handlers) {
  const spy = vi.fn(async (url, options = {}) => {
    for (const handler of handlers) {
      const result = handler(url, options);
      if (result) {
        return new Response(result.body === undefined ? null : JSON.stringify(result.body), {
          status: result.status ?? 200,
          headers: { 'Content-Type': 'application/json', 'X-Transaction-Id': 'server-txn-0001' },
        });
      }
    }
    throw new Error(`Unexpected request ${options.method ?? 'GET'} ${url}`);
  });
  vi.stubGlobal('fetch', spy);
  return spy;
}
