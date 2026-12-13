import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import App from './App.jsx';
import { AuthProvider } from './auth/AuthContext.jsx';
import { catalogHandler } from './test/catalogs.js';
import { mockFetch } from './test/fetchMock.js';

const VOTERS_PAGE = {
  items: [{
    id: 'v1', nationalId: '0912345675', firstName: 'Carlos', lastName: 'Benitez', facultyCode: 'FICA',
    pollingPlace: null, tableNumber: null, active: true, accountStatus: 'CREATED',
  }],
  page: 0, size: 20, totalItems: 1, totalPages: 1,
};

function loginResponse(...roles) {
  return {
    accessToken: 'token-123', tokenType: 'Bearer', expiresAt: '2099-01-01T00:00:00Z',
    sessionId: 's1', userId: 'u1', username: 'admin', roles, mustChangePassword: false,
  };
}

const sessionHandler = (url) => (url.endsWith('/v1/auth/sessions/current/heartbeat')
  || url.endsWith('/v1/auth/logout')) && { status: 204 };

function renderApp() {
  return render(<AuthProvider><App /></AuthProvider>);
}

async function signIn(user, username = 'admin', password = 'Admin123!') {
  await user.type(screen.getByLabelText('Usuario'), username);
  await user.type(screen.getByLabelText('Contraseña'), password);
  await user.click(screen.getByRole('button', { name: 'Ingresar' }));
}

function calls(fetchSpy, suffix) {
  return fetchSpy.mock.calls.filter(([url]) => url.endsWith(suffix));
}

describe('App', () => {
  it('administrator signs in, sends the first heartbeat and sees voters and the bulk import', async () => {
    const fetchSpy = mockFetch(
      (url) => url.endsWith('/v1/auth/login') && { body: loginResponse('ADMINISTRATOR', 'VOTER') },
      sessionHandler,
      catalogHandler,
      (url) => url.includes('/v1/voters?') && { body: VOTERS_PAGE },
      (url) => url.endsWith('/v1/polling-places') && { body: [] },
    );
    const user = userEvent.setup();
    renderApp();

    await signIn(user);

    expect(await screen.findByText('Benitez')).toBeInTheDocument();
    expect(screen.getByText('Por asignar')).toBeInTheDocument();
    expect(screen.getByText('admin (Administrador, Votante)')).toBeInTheDocument();
    const nav = screen.getByRole('navigation', { name: 'Secciones' });
    expect(within(nav).getByRole('button', { name: 'Carga masiva' })).toBeInTheDocument();
    expect(within(nav).getByRole('button', { name: 'Elecciones' })).toBeInTheDocument();
    expect(within(nav).getByRole('button', { name: 'Candidatos' })).toBeInTheDocument();
    expect(calls(fetchSpy, '/v1/auth/sessions/current/heartbeat')).toHaveLength(1);
    const loginBody = JSON.parse(calls(fetchSpy, '/v1/auth/login')[0][1].body);
    expect(loginBody.clientType).toBe('WEB');

    await user.click(screen.getByRole('button', { name: 'Registrar votante' }));
    expect(screen.getByRole('form', { name: 'Datos del votante' })).toBeInTheDocument();
  });

  it('analyst sees the list but neither the registration nor the bulk import', async () => {
    mockFetch(
      (url) => url.endsWith('/v1/auth/login') && { body: loginResponse('ANALYST') },
      sessionHandler,
      catalogHandler,
      (url) => url.includes('/v1/voters?') && { body: VOTERS_PAGE },
    );
    const user = userEvent.setup();
    renderApp();

    await signIn(user);

    expect(await screen.findByText('Benitez')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registrar votante' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Carga masiva' })).not.toBeInTheDocument();
  });

  it('searches by name', async () => {
    const fetchSpy = mockFetch(
      (url) => url.endsWith('/v1/auth/login') && { body: loginResponse('AUDITOR') },
      sessionHandler,
      catalogHandler,
      (url) => url.includes('/v1/voters?') && { body: VOTERS_PAGE },
    );
    const user = userEvent.setup();
    renderApp();
    await signIn(user);
    await screen.findByText('Benitez');

    await user.type(screen.getByLabelText('Buscar por cédula o nombre'), 'beni');
    await user.click(screen.getByRole('button', { name: 'Buscar' }));

    await screen.findByText('Benitez');
    const searches = fetchSpy.mock.calls.map(([url]) => url).filter((url) => url.includes('/v1/voters?'));
    expect(searches.at(-1)).toContain('query=beni');
  });

  it('rejects accounts without a web console role and closes their session', async () => {
    const fetchSpy = mockFetch(
      (url) => url.endsWith('/v1/auth/login') && { body: loginResponse('VOTER') },
      sessionHandler,
    );
    const user = userEvent.setup();
    renderApp();

    await signIn(user);

    expect(await screen.findByRole('alert')).toHaveTextContent('solo para administradores, analistas y auditores');
    expect(localStorage.getItem('votaseguro.session')).toBeNull();
    expect(calls(fetchSpy, '/v1/auth/logout')).toHaveLength(1);
  });

  it('explains that the account already has an open session', async () => {
    mockFetch((url) => url.endsWith('/v1/auth/login') && {
      status: 409, body: { code: 'SESSION_ALREADY_ACTIVE', detail: 'The account already has an active WEB session' },
    });
    const user = userEvent.setup();
    renderApp();

    await signIn(user);

    expect(await screen.findByRole('alert')).toHaveTextContent('ya tiene una sesión abierta');
  });

  it('shows the server message for wrong credentials', async () => {
    mockFetch((url) => url.endsWith('/v1/auth/login') && {
      status: 401, body: { code: 'INVALID_CREDENTIALS', detail: 'Invalid username or password' },
    });
    const user = userEvent.setup();
    renderApp();

    await signIn(user, 'admin', 'wrong');

    expect(await screen.findByRole('alert')).toHaveTextContent('Usuario o contraseña incorrectos.');
  });

  it('returns to the login page with a notice when the session is closed elsewhere', async () => {
    mockFetch(
      (url) => url.endsWith('/v1/auth/login') && { body: loginResponse('AUDITOR') },
      (url) => url.endsWith('/v1/auth/sessions/current/heartbeat') && { status: 204 },
      catalogHandler,
      (url) => url.includes('/v1/voters?') && { status: 401, body: { code: 'SESSION_ENDED' } },
    );
    const user = userEvent.setup();
    renderApp();

    await signIn(user);

    expect(await screen.findByRole('status')).toHaveTextContent('Su sesión terminó');
    expect(screen.getByRole('button', { name: 'Ingresar' })).toBeInTheDocument();
  });

  it('signs out and tells the auth service', async () => {
    const fetchSpy = mockFetch(
      (url) => url.endsWith('/v1/auth/login') && { body: loginResponse('AUDITOR') },
      sessionHandler,
      catalogHandler,
      (url) => url.includes('/v1/voters?') && { body: VOTERS_PAGE },
    );
    const user = userEvent.setup();
    renderApp();
    await signIn(user);
    await screen.findByText('Benitez');

    await user.click(screen.getByRole('button', { name: 'Cerrar sesión' }));

    expect(screen.getByRole('button', { name: 'Ingresar' })).toBeInTheDocument();
    expect(localStorage.getItem('votaseguro.session')).toBeNull();
    expect(calls(fetchSpy, '/v1/auth/logout')).toHaveLength(1);
  });
});
