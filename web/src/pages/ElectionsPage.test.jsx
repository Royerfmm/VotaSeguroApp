import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { catalogHandler } from '../test/catalogs.js';
import { mockFetch } from '../test/fetchMock.js';
import { heartbeatHandler, renderSignedIn } from '../test/renderSignedIn.jsx';
import ElectionsPage from './ElectionsPage.jsx';

const DRAFT = {
  id: 'e1', code: 'FEUE-2027', name: 'Elecciones FEUE 2027', description: null, scope: 'UNIVERSITY',
  facultyCode: null, votingDate: '2027-03-10', startsAt: '2027-03-10T12:00:00Z', endsAt: '2027-03-10T22:00:00Z',
  status: 'DRAFT', editable: true, version: 0,
  positions: [{ id: 'p1', name: 'Presidente', displayOrder: 1 }, { id: 'p2', name: 'Secretario', displayOrder: 2 }],
};
const OPEN = { ...DRAFT, id: 'e2', code: 'CONSEJO-2027', name: 'Consejo', status: 'OPEN', editable: false };

function page(...items) {
  return { items, page: 0, size: 20, totalItems: items.length, totalPages: 1 };
}

describe('ElectionsPage', () => {
  it('lists elections with their authorities and status', async () => {
    mockFetch(heartbeatHandler, (url) => url.includes('/v1/elections?') && { body: page(DRAFT, OPEN) });
    renderSignedIn(<ElectionsPage />);

    expect(await screen.findByText('Elecciones FEUE 2027')).toBeInTheDocument();
    expect(screen.getAllByText('Presidente, Secretario')).toHaveLength(2);
    const table = screen.getByRole('table');
    expect(within(table).getByText('Borrador')).toHaveClass('badge-draft');
    expect(within(table).getByText('Abierta')).toHaveClass('badge-open');
    expect(screen.getByText('2 elección(es)')).toBeInTheDocument();
    const openRow = screen.getByText('Consejo').closest('tr');
    expect(within(openRow).queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument();
    expect(within(openRow).getByRole('button', { name: 'Cerrar votación' })).toBeInTheDocument();
  });

  it('creates an election with its authorities in ballot order', async () => {
    const fetchSpy = mockFetch(
      heartbeatHandler,
      catalogHandler,
      (url, options) => url.endsWith('/v1/elections') && options.method === 'POST'
        && { status: 201, body: { ...DRAFT, ...JSON.parse(options.body) } },
      (url) => url.includes('/v1/elections?') && { body: page() },
    );
    const user = userEvent.setup();
    renderSignedIn(<ElectionsPage />);

    await user.click(await screen.findByRole('button', { name: 'Nueva elección' }));
    await user.type(screen.getByLabelText('Código (por ejemplo FEUE-2027)'), 'FEUE-2027');
    await user.type(screen.getByLabelText('Nombre'), 'Elecciones FEUE 2027');
    await user.type(screen.getByLabelText('Fecha de la votación'), '2027-03-10');
    await user.type(screen.getByLabelText('Autoridad 1'), 'Secretario');
    await user.click(screen.getByRole('button', { name: 'Agregar autoridad' }));
    await user.type(screen.getByLabelText('Autoridad 2'), 'Presidente');
    await user.click(screen.getAllByRole('button', { name: 'Subir' })[0]);
    await user.click(screen.getByRole('button', { name: 'Guardar' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Elección Elecciones FEUE 2027 (FEUE-2027) creada');
    const post = fetchSpy.mock.calls.find(([url, options]) => url.endsWith('/v1/elections') && options.method === 'POST');
    const body = JSON.parse(post[1].body);
    expect(body.positions.map((position) => position.name)).toEqual(['Presidente', 'Secretario']);
    expect(body.facultyCode).toBeNull();
  });

  it('schedules a draft after confirming', async () => {
    const fetchSpy = mockFetch(
      heartbeatHandler,
      (url, options) => url.endsWith('/v1/elections/e1/schedule') && options.method === 'POST'
        && { body: { ...DRAFT, status: 'SCHEDULED', editable: false } },
      (url) => url.includes('/v1/elections?') && { body: page(DRAFT) },
    );
    const user = userEvent.setup();
    renderSignedIn(<ElectionsPage confirm={() => true} />);

    await user.click(await screen.findByRole('button', { name: 'Programar' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Elección Elecciones FEUE 2027: Programada.');
    expect(fetchSpy.mock.calls.some(([url]) => url.endsWith('/schedule'))).toBe(true);
  });

  it('does nothing when the confirmation is declined', async () => {
    const fetchSpy = mockFetch(heartbeatHandler, (url) => url.includes('/v1/elections?') && { body: page(DRAFT) });
    const user = userEvent.setup();
    renderSignedIn(<ElectionsPage confirm={() => false} />);

    await user.click(await screen.findByRole('button', { name: 'Cancelar elección' }));

    await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
    expect(fetchSpy.mock.calls.some(([url]) => url.endsWith('/cancel'))).toBe(false);
  });

  it('shows the error when the status change is refused', async () => {
    mockFetch(
      heartbeatHandler,
      (url) => url.endsWith('/v1/elections/e1/schedule') && {
        status: 422, body: { status: 422, code: 'INVALID_ELECTION_DATES', detail: 'past' },
      },
      (url) => url.includes('/v1/elections?') && { body: page(DRAFT) },
    );
    const user = userEvent.setup();
    renderSignedIn(<ElectionsPage confirm={() => true} />);

    await user.click(await screen.findByRole('button', { name: 'Programar' }));

    expect(await screen.findByRole('alert')).toBeInTheDocument();
  });

  it('analysts only read', async () => {
    mockFetch(heartbeatHandler, (url) => url.includes('/v1/elections?') && { body: page(DRAFT) });
    renderSignedIn(<ElectionsPage />, ['ANALYST']);

    expect(await screen.findByText('Elecciones FEUE 2027')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Nueva elección' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument();
  });
});
