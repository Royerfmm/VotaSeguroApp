import { download, request } from './httpClient.js';

export function searchVoters(token, { query = '', facultyCode = '', accountStatus = '' } = {}, page = 0, size = 20) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (query.trim()) params.set('query', query.trim());
  if (facultyCode) params.set('facultyCode', facultyCode);
  if (accountStatus) params.set('accountStatus', accountStatus);
  return request(`/v1/voters?${params}`, { token });
}

export function getVoter(token, nationalId) {
  return request(`/v1/voters/by-national-id/${nationalId}`, { token });
}

export function registerVoter(token, voter) {
  return request('/v1/voters', { method: 'POST', body: voter, token });
}

export function updateVoter(token, nationalId, voter) {
  return request(`/v1/voters/${nationalId}`, { method: 'PUT', body: voter, token });
}

export function changeVoterStatus(token, nationalId, active) {
  return request(`/v1/voters/${nationalId}/status`, { method: 'PATCH', body: { active }, token });
}

export function retryAccount(token, nationalId) {
  return request(`/v1/voters/${nationalId}/account`, { method: 'POST', token });
}

export function retryPendingAccounts(token) {
  return request('/v1/voters/accounts/retry', { method: 'POST', token });
}

export function listPollingPlaces(token) {
  return request('/v1/polling-places', { token });
}

export function importVoters(token, file, dryRun) {
  const form = new FormData();
  form.append('file', file);
  return request(`/v1/voters/imports?dryRun=${dryRun ? 'true' : 'false'}`, { method: 'POST', form, token });
}

export function getImport(token, importId) {
  return request(`/v1/voters/imports/${importId}`, { token });
}

export function downloadTemplate(token, format) {
  return download(`/v1/voters/imports/template?format=${format}`, { token });
}
