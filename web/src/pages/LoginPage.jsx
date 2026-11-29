import { useState } from 'react';
import { ApiError } from '../api/httpClient.js';
import { useAuth } from '../auth/AuthContext.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import { messages } from '../i18n/messages.js';

export default function LoginPage() {
  const { login, endReason } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await login(username.trim(), password);
    } catch (err) {
      if (err instanceof ApiError || err.name === 'RoleNotAllowedError') {
        setError(err);
      } else {
        setError({ userMessage: messages.login.serviceUnavailable });
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="login">
      <form className="card" onSubmit={handleSubmit} aria-label={messages.login.formLabel}>
        <h1>{messages.appTitle}</h1>
        {endReason && !error && (
          <p className="notice" role="status">{messages.login.sessionEnded[endReason]}</p>
        )}
        <label htmlFor="username">{messages.login.username}</label>
        <input
          id="username"
          autoComplete="username"
          value={username}
          onChange={(event) => setUsername(event.target.value)}
          required
        />
        <label htmlFor="password">{messages.login.password}</label>
        <input
          id="password"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          required
        />
        <ErrorMessage error={error} />
        <button type="submit" disabled={submitting}>
          {submitting ? messages.login.submitting : messages.login.submit}
        </button>
      </form>
    </main>
  );
}
