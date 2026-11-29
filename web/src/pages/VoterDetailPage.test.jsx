import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import VoterDetailPage from './VoterDetailPage.jsx';
import { catalogHandler } from '../test/catalogs.js';
import { mockFetch } from '../test/fetchMock.js';
import { heartbeatHandler, renderSignedIn } from '../test/renderSignedIn.jsx';

const VOTER = {
  id: 'v1', nationalId: '1712345675', firstName: 'Maria', lastName: 'Andrade', birthDate: '1995-03-14',
  email: 'maria@uce.edu.ec', phone: null, facultyCode: 'FICA', pollingPlace: null, tableNumber: null,
  residence: { parishCode: '170150', mainStreet: 'Av. America', secondaryStreet: null, houseNumber: 'N25-10', reference: null },
  address: 'Av. America N25-10', active: true, accountStatus: 'CREATED',
};

const ACCOUNT = {
  username: '1712345675', roles: ['VOTER'], active: true, mustChangePassword: true, welcomeStatus: 'QUEUED',
  openSessions: [{ id: 's9', clientType: 'MOBILE', deviceLabel: 'Pixel', lastSeenAt: '2026-11-26T15:00:00Z' }],
};

describe('VoterDetailPage', () => {
  it('shows the voter with the place to assign, and makes the voter a polling officer', async () => {
    const fetchSpy = mockFetch(
      heartbeatHandler,
      catalogHandler,
      (url) => url.endsWith('/v1/voters/by-national-id/1712345675') && { body: VOTER },
      (url, options) => url.endsWith('/v1/auth/accounts/1712345675/roles') && options.method === 'PUT'
        && { body: { ...ACCOUNT, roles: ['VOTER', 'POLLING_OFFICER'], openSessions: [] } },
      (url) => url.endsWith('/v1/auth/accounts/1712345675') && { body: ACCOUNT },
    );
    const user = userEvent.setup();
    renderSignedIn(<VoterDetailPage nationalId="1712345675" onBack={vi.fn()} />);

    expect(await screen.findByText('Quito, Quito, Pichincha')).toBeInTheDocument();
    expect(screen.getByText('Por asignar')).toBeInTheDocument();
    expect(await screen.findByText('Facultad de Ingeniería y Ciencias Aplicadas')).toBeInTheDocument();
    expect(await screen.findByText(/Móvil \(Pixel\)/)).toBeInTheDocument();

    await user.click(screen.getByLabelText('Miembro de mesa'));
    await user.click(screen.getByRole('button', { name: 'Guardar roles' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Roles actualizados');
    const rolesCall = fetchSpy.mock.calls.find(([url, options]) => url.endsWith('/roles') && options.method === 'PUT');
    expect(JSON.parse(rolesCall[1].body)).toEqual({ roles: ['VOTER', 'POLLING_OFFICER'] });
  });

  it('creates the missing account of a pending voter', async () => {
    mockFetch(
      heartbeatHandler,
      catalogHandler,
      (url) => url.endsWith('/v1/voters/by-national-id/1712345675') && { body: { ...VOTER, accountStatus: 'PENDING' } },
      (url, options) => url.endsWith('/v1/voters/1712345675/account') && options.method === 'POST' && { body: VOTER },
      (url) => url.endsWith('/v1/auth/accounts/1712345675') && { body: ACCOUNT },
    );
    const user = userEvent.setup();
    renderSignedIn(<VoterDetailPage nationalId="1712345675" onBack={vi.fn()} />);

    await user.click(await screen.findByRole('button', { name: 'Crear cuenta' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Cuenta creada');
    expect(screen.queryByRole('button', { name: 'Crear cuenta' })).not.toBeInTheDocument();
  });

  it('analysts only read the voter', async () => {
    mockFetch(
      heartbeatHandler,
      catalogHandler,
      (url) => url.endsWith('/v1/voters/by-national-id/1712345675') && { body: VOTER },
    );
    renderSignedIn(<VoterDetailPage nationalId="1712345675" onBack={vi.fn()} />, ['ANALYST']);

    expect(await screen.findByText('Maria Andrade')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Guardar roles' })).not.toBeInTheDocument();
  });
});
