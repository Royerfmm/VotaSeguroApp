import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { mockFetch } from '../test/fetchMock.js';
import { heartbeatHandler, renderSignedIn } from '../test/renderSignedIn.jsx';
import CandidatesPage from './CandidatesPage.jsx';

const DRAFT = {
  id: 'e1', code: 'FEUE-2027', name: 'Elecciones FEUE 2027', scope: 'UNIVERSITY', votingDate: '2027-03-10',
  status: 'DRAFT', editable: true, version: 0,
  positions: [{ id: 'p1', name: 'Presidente', displayOrder: 1 }, { id: 'p2', name: 'Secretario', displayOrder: 2 }],
};
const SCHEDULED = { ...DRAFT, id: 'e2', code: 'CONSEJO-2027', name: 'Consejo', status: 'SCHEDULED', editable: false };
const CANCELLED = { ...DRAFT, id: 'e3', code: 'OLD-2026', name: 'Anterior', status: 'CANCELLED', editable: false };

const LIST = {
  id: 'l1', electionId: 'e1', name: 'Unidad', acronym: 'UN', ballotNumber: 1, color: '#1F4E79', version: 0,
  candidates: [{
    id: 'c1', listId: 'l1', electionId: 'e1', positionId: 'p1', positionName: 'Presidente',
    nationalId: '1712345675', firstNames: 'Ana', lastNames: 'Pérez', fullName: 'Ana Pérez', version: 0,
  }],
};

const electionsHandler = (url) => url.includes('/v1/elections?')
  && { body: { items: [DRAFT, SCHEDULED, CANCELLED], page: 0, size: 100, totalItems: 3, totalPages: 1 } };

async function choose(user, label) {
  await user.selectOptions(await screen.findByLabelText('Elección'), screen.getByRole('option', { name: label }));
}

describe('CandidatesPage', () => {
  it('shows one row per authority for each list, without cancelled elections', async () => {
    mockFetch(heartbeatHandler, electionsHandler,
      (url) => url.endsWith('/v1/candidate-lists?electionId=e1') && { body: [LIST] });
    const user = userEvent.setup();
    renderSignedIn(<CandidatesPage />);

    expect(await screen.findByRole('option', { name: /Consejo/ })).toBeInTheDocument();
    expect(screen.queryByRole('option', { name: /Anterior/ })).not.toBeInTheDocument();
    await choose(user, 'Elecciones FEUE 2027 (FEUE-2027) - Borrador');

    expect(await screen.findByText('Lista 1: Unidad (UN)')).toBeInTheDocument();
    expect(screen.getByText('Ana Pérez (1712345675)')).toBeInTheDocument();
    const secretaryRow = screen.getByText('Secretario').closest('tr');
    expect(within(secretaryRow).getByText('Sin candidato')).toBeInTheDocument();
    expect(within(secretaryRow).getByRole('button', { name: 'Agregar' })).toBeInTheDocument();
  });

  it('adds a candidate by national id to the free authority', async () => {
    const fetchSpy = mockFetch(heartbeatHandler, electionsHandler,
      (url, options) => url.endsWith('/v1/candidate-lists/l1/candidates') && options.method === 'POST' && {
        status: 201,
        body: { ...LIST.candidates[0], id: 'c2', positionId: 'p2', positionName: 'Secretario', fullName: 'Luis Mora' },
      },
      (url) => url.endsWith('/v1/candidate-lists?electionId=e1') && { body: [LIST] });
    const user = userEvent.setup();
    renderSignedIn(<CandidatesPage />);

    await choose(user, 'Elecciones FEUE 2027 (FEUE-2027) - Borrador');
    await user.type(await screen.findByLabelText('Cédula del candidato: Secretario'), '0912345675');
    await user.click(screen.getByRole('button', { name: 'Agregar' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Luis Mora agregado como candidato a Secretario.');
    const post = fetchSpy.mock.calls.find(([url]) => url.endsWith('/candidates'));
    expect(JSON.parse(post[1].body)).toEqual({ nationalId: '0912345675', positionId: 'p2' });
  });

  it('creates a list', async () => {
    const fetchSpy = mockFetch(heartbeatHandler, electionsHandler,
      (url, options) => url.endsWith('/v1/candidate-lists') && options.method === 'POST'
        && { status: 201, body: { ...LIST, id: 'l2', name: 'Cambio', candidates: [] } },
      (url) => url.endsWith('/v1/candidate-lists?electionId=e1') && { body: [] });
    const user = userEvent.setup();
    renderSignedIn(<CandidatesPage />);

    await choose(user, 'Elecciones FEUE 2027 (FEUE-2027) - Borrador');
    expect(await screen.findByText('Esta elección todavía no tiene listas.')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Nueva lista' }));
    await user.type(screen.getByLabelText('Nombre de la lista'), 'Cambio');
    await user.type(screen.getByLabelText('Número en la papeleta'), '2');
    await user.click(screen.getByRole('button', { name: 'Guardar lista' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Lista Cambio creada.');
    const post = fetchSpy.mock.calls.find(([url, options]) => url.endsWith('/v1/candidate-lists')
      && options.method === 'POST');
    expect(JSON.parse(post[1].body)).toMatchObject({ electionId: 'e1', name: 'Cambio', ballotNumber: 2 });
  });

  it('removes a candidate and deletes a list after confirming', async () => {
    const fetchSpy = mockFetch(heartbeatHandler, electionsHandler,
      (url, options) => options.method === 'DELETE' && { status: 204 },
      (url) => url.endsWith('/v1/candidate-lists?electionId=e1') && { body: [LIST] });
    const user = userEvent.setup();
    renderSignedIn(<CandidatesPage confirm={() => true} />);

    await choose(user, 'Elecciones FEUE 2027 (FEUE-2027) - Borrador');
    await user.click(await screen.findByRole('button', { name: 'Quitar' }));
    await user.click(screen.getByRole('button', { name: 'Eliminar lista' }));

    const deletes = fetchSpy.mock.calls.filter(([, options]) => options.method === 'DELETE').map(([url]) => url);
    expect(deletes.some((url) => url.endsWith('/v1/candidates/c1'))).toBe(true);
    expect(deletes.some((url) => url.endsWith('/v1/candidate-lists/l1'))).toBe(true);
  });

  it('is read only for a scheduled election and shows the ballot preview', async () => {
    mockFetch(heartbeatHandler, electionsHandler,
      (url) => url.endsWith('/v1/candidate-lists?electionId=e2') && { body: [{ ...LIST, electionId: 'e2' }] },
      (url) => url.endsWith('/v1/ballots/e2') && {
        body: {
          electionId: 'e2', electionCode: 'CONSEJO-2027', electionName: 'Consejo', votingDate: '2027-03-10',
          status: 'SCHEDULED', sections: [{
            positionId: 'p1', positionName: 'Presidente', displayOrder: 1, options: [{
              candidateId: 'c1', fullName: 'Ana Pérez', listId: 'l1', listName: 'Unidad', listAcronym: 'UN',
              ballotNumber: 1, color: '#1F4E79',
            }],
          }],
        },
      });
    const user = userEvent.setup();
    renderSignedIn(<CandidatesPage />);

    await choose(user, 'Consejo (CONSEJO-2027) - Programada');
    expect(await screen.findByText(/solo se pueden consultar/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Nueva lista' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Quitar' })).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Vista previa de la papeleta' }));
    const preview = await screen.findByRole('region', { name: 'Vista previa de la papeleta' });
    expect(within(preview).getByText('1. Ana Pérez - Unidad')).toBeInTheDocument();
    expect(within(preview).getByText('Voto en blanco')).toBeInTheDocument();
  });

  it('shows the error when the voter registry refuses the candidate', async () => {
    mockFetch(heartbeatHandler, electionsHandler,
      (url) => url.endsWith('/candidates') && {
        status: 422, body: { status: 422, code: 'CANDIDATE_VOTER_INACTIVE', detail: 'inactive' },
      },
      (url) => url.endsWith('/v1/candidate-lists?electionId=e1') && { body: [LIST] });
    const user = userEvent.setup();
    renderSignedIn(<CandidatesPage />);

    await choose(user, 'Elecciones FEUE 2027 (FEUE-2027) - Borrador');
    await user.type(await screen.findByLabelText('Cédula del candidato: Secretario'), '0912345675');
    await user.click(screen.getByRole('button', { name: 'Agregar' }));

    expect(await screen.findByRole('alert')).toBeInTheDocument();
  });
});
