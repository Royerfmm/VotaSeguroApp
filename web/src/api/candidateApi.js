import { request } from './httpClient.js';

export function listCandidateLists(token, electionId) {
  return request(`/v1/candidate-lists?electionId=${electionId}`, { token });
}

export function createCandidateList(token, list) {
  return request('/v1/candidate-lists', { method: 'POST', body: list, token });
}

export function updateCandidateList(token, id, list) {
  return request(`/v1/candidate-lists/${id}`, { method: 'PUT', body: list, token });
}

export function deleteCandidateList(token, id) {
  return request(`/v1/candidate-lists/${id}`, { method: 'DELETE', token });
}

export function addCandidate(token, listId, candidate) {
  return request(`/v1/candidate-lists/${listId}/candidates`, { method: 'POST', body: candidate, token });
}

export function removeCandidate(token, id) {
  return request(`/v1/candidates/${id}`, { method: 'DELETE', token });
}

export function getBallot(token, electionId) {
  return request(`/v1/ballots/${electionId}`, { token });
}
