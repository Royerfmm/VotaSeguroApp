import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import VoterForm from './VoterForm.jsx';
import { ApiError } from '../api/httpClient.js';
import { catalogHandler } from '../test/catalogs.js';
import { mockFetch } from '../test/fetchMock.js';

const PLACES = [{ code: 'PP-UIO-001', name: 'Central School', canton: 'Quito' }];

async function chooseResidence(user) {
  await user.selectOptions(await screen.findByLabelText('Provincia'), '17');
  await user.selectOptions(await screen.findByLabelText('Cantón'), '1701');
  await screen.findByRole('option', { name: 'Quito (urbana)' });
  await user.selectOptions(screen.getByLabelText('Parroquia'), '170150');
  await user.type(screen.getByLabelText('Calle principal'), 'Av. America');
  await user.type(screen.getByLabelText('Número de casa'), 'N25-10');
}

async function fillForm(user, nationalId) {
  await user.type(screen.getByLabelText('Cédula'), nationalId);
  await user.type(screen.getByLabelText('Nombres'), 'Maria');
  await user.type(screen.getByLabelText('Apellidos'), 'Andrade');
  await user.type(screen.getByLabelText('Fecha de nacimiento'), '1995-03-14');
  await user.type(screen.getByLabelText('Correo electrónico'), 'maria@uce.edu.ec');
  await chooseResidence(user);
  await screen.findByRole('option', { name: 'Facultad de Ingeniería y Ciencias Aplicadas' });
  await user.selectOptions(screen.getByLabelText('Facultad'), 'FICA');
}

function renderForm(props) {
  mockFetch(catalogHandler);
  return render(<VoterForm token="token" pollingPlaces={PLACES} {...props} />);
}

describe('VoterForm', () => {
  it('blocks an invalid national id without calling the server', async () => {
    const onSubmit = vi.fn();
    const user = userEvent.setup();
    renderForm({ onSubmit });

    await fillForm(user, '1712345676');
    await user.click(screen.getByRole('button', { name: 'Registrar votante' }));

    expect(screen.getByRole('alert')).toHaveTextContent('no es una cédula ecuatoriana válida');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('submits the voter with residence and faculty, leaving the polling place to assign', async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const user = userEvent.setup();
    renderForm({ onSubmit });

    await fillForm(user, '1712345675');
    await user.click(screen.getByRole('button', { name: 'Registrar votante' }));

    expect(onSubmit).toHaveBeenCalledWith({
      nationalId: '1712345675', firstName: 'Maria', lastName: 'Andrade', birthDate: '1995-03-14',
      email: 'maria@uce.edu.ec', phone: null, facultyCode: 'FICA', pollingPlaceCode: null, tableNumber: null,
      residence: {
        parishCode: '170150', mainStreet: 'Av. America', secondaryStreet: null, houseNumber: 'N25-10', reference: null,
      },
    });
    expect(screen.getByLabelText('Cédula')).toHaveValue('');
  });

  it('asks for the polling place and table together', async () => {
    const onSubmit = vi.fn();
    const user = userEvent.setup();
    renderForm({ onSubmit });

    await fillForm(user, '1712345675');
    await user.type(screen.getByLabelText('Número de mesa'), '12');
    await user.click(screen.getByRole('button', { name: 'Registrar votante' }));

    expect(screen.getByRole('alert')).toHaveTextContent('lugar de votación y el número de mesa juntos');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('edits a voter: the national id is fixed and the residence is loaded from the parish', async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    const user = userEvent.setup();
    const voter = {
      nationalId: '1712345675', firstName: 'Maria', lastName: 'Andrade', birthDate: '1995-03-14',
      email: 'maria@uce.edu.ec', phone: '0991234567', facultyCode: 'FICA', pollingPlace: null, tableNumber: null,
      residence: { parishCode: '170150', mainStreet: 'Av. America', secondaryStreet: null, houseNumber: 'N25-10', reference: null },
    };
    renderForm({ onSubmit, voter });

    expect(screen.getByLabelText('Cédula')).toBeDisabled();
    expect(await screen.findByRole('option', { name: 'Quito (urbana)' })).toBeInTheDocument();
    expect(screen.getByLabelText('Provincia')).toHaveValue('17');
    await user.clear(screen.getByLabelText('Nombres'));
    await user.type(screen.getByLabelText('Nombres'), 'María José');
    await user.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({
      nationalId: undefined, firstName: 'María José', phone: '0991234567',
      residence: expect.objectContaining({ parishCode: '170150' }),
    }));
  });

  it('shows the server error when registration fails', async () => {
    const onSubmit = vi.fn().mockRejectedValue(
      new ApiError(409, { code: 'DUPLICATE_VOTER', detail: 'A voter with national id 1712345675 already exists' }, 'txn-1'),
    );
    const user = userEvent.setup();
    renderForm({ onSubmit });

    await fillForm(user, '1712345675');
    await user.click(screen.getByRole('button', { name: 'Registrar votante' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Ya existe un votante registrado con esa cédula.');
    expect(screen.getByLabelText('Cédula')).toHaveValue('1712345675');
  });
});
