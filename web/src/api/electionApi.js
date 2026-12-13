import { request } from './httpClient.js';

export function searchElections(token, { status = '', query = '' } = {}, page = 0, size = 20) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (status) params.set('status', status);
  if (query.trim()) params.set('query', query.trim());
  return request(`/v1/elections?${params}`, { token });
}

export function getElection(token, id) {
  return request(`/v1/elections/${id}`, { token });
}

export function createElection(token, election) {
  return request('/v1/elections', { method: 'POST', body: election, token });
}

export function updateElection(token, id, election) {
  return request(`/v1/elections/${id}`, { method: 'PUT', body: election, token });
}

/** action: schedule, draft, cancel or close. */
export function changeElectionStatus(token, id, action) {
  return request(`/v1/elections/${id}/${action}`, { method: 'POST', token });
}
