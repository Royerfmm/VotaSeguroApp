import { request } from './httpClient.js';

function browserLabel() {
  const agent = navigator.userAgent ?? '';
  const known = ['Edg', 'Chrome', 'Firefox', 'Safari'].find((name) => agent.includes(name));
  return known === 'Edg' ? 'Edge' : (known ?? 'Navegador');
}

export function login(username, password) {
  return request('/v1/auth/login', {
    method: 'POST',
    body: { username, password, clientType: 'WEB', deviceLabel: browserLabel() },
  });
}

export function heartbeat(token) {
  return request('/v1/auth/sessions/current/heartbeat', { method: 'POST', token });
}

export function refreshToken(token) {
  return request('/v1/auth/sessions/current/refresh', { method: 'POST', token });
}

export function logout(token) {
  return request('/v1/auth/logout', { method: 'POST', token });
}

export function getAccount(token, username) {
  return request(`/v1/auth/accounts/${encodeURIComponent(username)}`, { token });
}

export function changeRoles(token, username, roles) {
  return request(`/v1/auth/accounts/${encodeURIComponent(username)}/roles`, {
    method: 'PUT', body: { roles }, token,
  });
}

export function endSessions(token, username) {
  return request(`/v1/auth/accounts/${encodeURIComponent(username)}/sessions`, { method: 'DELETE', token });
}

export function resendWelcome(token, username) {
  return request(`/v1/auth/accounts/${encodeURIComponent(username)}/welcome`, { method: 'POST', token });
}
