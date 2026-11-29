import { request } from './httpClient.js';

/**
 * Catalogs of the voting district service. They change only with a release, so answers are kept in memory
 * for the life of the page.
 */
const cache = new Map();

function cached(token, path) {
  if (!cache.has(path)) {
    cache.set(path, request(path, { token }).catch((error) => {
      cache.delete(path);
      throw error;
    }));
  }
  return cache.get(path);
}

export function clearCatalogCache() {
  cache.clear();
}

export const listProvinces = (token) => cached(token, '/v1/provinces');
export const listCantons = (token, provinceCode) => cached(token, `/v1/provinces/${provinceCode}/cantons`);
export const listParishes = (token, cantonCode) => cached(token, `/v1/cantons/${cantonCode}/parishes`);
export const getParish = (token, parishCode) => cached(token, `/v1/parishes/${parishCode}`);
export const listFaculties = (token) => cached(token, '/v1/faculties');
