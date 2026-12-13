import { expect, test } from '@playwright/test';
import { randomNationalId, signIn, signOut, testEmail } from './support.js';

// The tests of this file share one browser page and one sign-in: the gateway allows few sign-ins per minute.
// One test voter is registered per run and left inactive at the end (test data cleanup).
const nationalId = randomNationalId();
let page;

test.describe.configure({ mode: 'serial' });

test.describe('Voter management', () => {
  test.beforeAll(async ({ browser }) => {
    page = await browser.newPage();
    await signIn(page);
    await expect(page.getByRole('button', { name: 'Cerrar sesión' })).toBeVisible();
  });

  test.afterAll(async () => {
    // Always end the web session, so the next run can sign in again.
    if (await page.getByRole('button', { name: 'Cerrar sesión' }).isVisible()) {
      await signOut(page);
    }
    await page.close();
  });

  // The shared page is not covered by the automatic screenshots: each step attaches its own to the report.
  async function evidence(name) {
    await test.info().attach(name, { body: await page.screenshot({ fullPage: true }), contentType: 'image/png' });
  }

  test.afterEach(async ({}, testInfo) => {
    if (testInfo.status !== testInfo.expectedStatus) {
      await evidence('failure');
    }
  });

  async function openVoter() {
    await page.getByRole('button', { name: 'Votantes' }).click();
    await page.getByLabel('Buscar por cédula o nombre').fill(nationalId);
    await page.getByRole('button', { name: 'Buscar', exact: true }).click();
    await page.getByRole('button', { name: nationalId }).click();
  }

  test('registers a voter from the form', async () => {
    await page.getByRole('button', { name: 'Registrar votante' }).click();
    const form = page.getByRole('form', { name: 'Datos del votante' });
    await form.getByLabel('Cédula').fill(nationalId);
    await form.getByLabel('Nombres').fill('QA AUTO');
    await form.getByLabel('Apellidos').fill('Prueba E2E');
    await form.getByLabel('Fecha de nacimiento').fill('2000-01-15');
    await form.getByLabel('Correo electrónico').fill(testEmail);
    await form.getByLabel('Teléfono').fill('0991234567');
    await form.getByLabel('Provincia').selectOption('17');
    await form.getByLabel('Cantón').selectOption('1701');
    await form.getByLabel('Parroquia').selectOption('170157');
    await form.getByLabel('Calle principal').fill('Av. Universitaria');
    await form.getByLabel('Facultad').selectOption('FICA');
    await form.getByRole('button', { name: 'Registrar votante' }).click();

    await expect(page.getByRole('status')).toContainText(`(${nationalId})`);
    await evidence('voter-registered');
  });

  test('finds the voter by national id and opens the detail', async () => {
    await openVoter();

    await expect(page.getByText('Prueba E2E').first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Desactivar votante' })).toBeVisible();
    await evidence('voter-detail');
  });

  test('deactivates the voter (test data cleanup)', async () => {
    await page.getByRole('button', { name: 'Desactivar votante' }).click();

    await expect(page.getByText('El votante y su cuenta quedaron desactivados')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Activar votante' })).toBeVisible();
    await evidence('voter-deactivated');
  });

  test('validates an import file without saving it', async () => {
    await page.getByRole('button', { name: 'Carga masiva' }).click();
    await expect(page.getByRole('heading', { name: 'Carga masiva de votantes' })).toBeVisible();

    // One valid row and one row with an invalid national id; "Validar sin guardar" stores nothing.
    const rows = [
      'cedula;nombres;apellidos;fecha_nacimiento;correo;telefono;codigo_parroquia;calle_principal;'
        + 'calle_secundaria;numero_casa;referencia;codigo_facultad',
      `${randomNationalId()};QA AUTO;Validacion;2000-01-15;${testEmail};0991234567;170157;Av. Universitaria;;;;FICA`,
      `1234567890;QA AUTO;Cedula invalida;2000-01-15;${testEmail};0991234567;170157;Av. Universitaria;;;;FICA`,
    ];
    await page.getByLabel('Archivo').setInputFiles({
      name: 'qa-auto-import.csv',
      mimeType: 'text/csv',
      buffer: Buffer.from(rows.join('\n'), 'utf-8'),
    });
    await page.getByRole('button', { name: 'Validar sin guardar' }).click();

    await expect(page.getByRole('heading', { name: 'Resultado de la validación' })).toBeVisible();
    await expect(page.getByText('2 fila(s) leídas, 1 válidas, 1 con errores.')).toBeVisible();
    await expect(page.getByText('La cédula no es válida.')).toBeVisible();
    await evidence('import-validation');
  });
});
