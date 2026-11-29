import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import VoterImportPage from './VoterImportPage.jsx';
import { mockFetch } from '../test/fetchMock.js';
import { heartbeatHandler, renderSignedIn } from '../test/renderSignedIn.jsx';

const FILE = new File(['cedula;nombres\n1712345675;Maria'], 'votantes.csv', { type: 'text/csv' });

function importResult(overrides) {
  return {
    id: 'i1', fileName: 'votantes.csv', dryRun: false, totalRows: 2, importedRows: 1, rejectedRows: 1,
    accounts: { pending: 0, created: 1, failed: 0 },
    errors: [{ line: 3, field: 'birthDate', code: 'UNDERAGE_VOTER', message: 'too young' }],
    ...overrides,
  };
}

describe('VoterImportPage', () => {
  it('validates a file without saving and lists the rows with errors', async () => {
    const fetchSpy = mockFetch(
      heartbeatHandler,
      (url, options) => url.includes('/v1/voters/imports?dryRun=true') && options.method === 'POST'
        && { body: importResult({ id: null, dryRun: true, accounts: null }) },
    );
    const user = userEvent.setup();
    renderSignedIn(<VoterImportPage />);

    await user.upload(screen.getByLabelText('Archivo'), FILE);
    await user.click(screen.getByRole('button', { name: 'Validar sin guardar' }));

    expect(await screen.findByRole('heading', { name: 'Resultado de la validación' })).toBeInTheDocument();
    expect(screen.getByText('2 fila(s) leídas, 1 válidas, 1 con errores.')).toBeInTheDocument();
    expect(screen.getByText('fecha_nacimiento')).toBeInTheDocument();
    expect(screen.getByText('El votante debe tener al menos 16 años.')).toBeInTheDocument();
    const [, options] = fetchSpy.mock.calls.find(([url]) => url.includes('/imports'));
    expect(options.body.get('file').name).toBe('votantes.csv');
  });

  it('imports the file and offers to retry the accounts that failed', async () => {
    mockFetch(
      heartbeatHandler,
      (url) => url.includes('/v1/voters/imports?dryRun=false')
        && { status: 201, body: importResult({ accounts: { pending: 0, created: 0, failed: 1 } }) },
      (url) => url.endsWith('/v1/voters/accounts/retry') && { status: 202, body: { queued: 1 } },
      (url) => url.endsWith('/v1/voters/imports/i1') && { body: importResult({ accounts: { pending: 1, created: 0, failed: 0 } }) },
    );
    const user = userEvent.setup();
    renderSignedIn(<VoterImportPage />);

    await user.upload(screen.getByLabelText('Archivo'), FILE);
    await user.click(screen.getByRole('button', { name: 'Importar' }));
    expect(await screen.findByText('Cuentas: 0 creadas, 0 pendientes, 1 con error.')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Reintentar cuentas pendientes' }));

    expect(await screen.findByRole('status')).toHaveTextContent('1 cuenta(s) en cola para crearse.');
    expect(screen.getByText('Cuentas: 0 creadas, 1 pendientes, 0 con error.')).toBeInTheDocument();
  });

  it('asks for a file first', async () => {
    mockFetch(heartbeatHandler);
    const user = userEvent.setup();
    renderSignedIn(<VoterImportPage />);

    await user.click(screen.getByRole('button', { name: 'Importar' }));

    expect(screen.getByRole('alert')).toHaveTextContent('Seleccione un archivo.');
  });
});
