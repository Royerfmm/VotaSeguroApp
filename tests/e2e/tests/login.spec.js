import { expect, test } from '@playwright/test';
import { account, signIn, signOut } from './support.js';

test.describe('Sign in to the web console', () => {
  test('rejects a wrong password with a message in Spanish', async ({ page }) => {
    await signIn(page, 'Wrong-password-123');
    await expect(page.getByText('Usuario o contraseña incorrectos.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Cerrar sesión' })).toHaveCount(0);
  });

  test('signs in, shows the sections of an administrator and signs out', async ({ page }) => {
    await signIn(page);
    await expect(page.getByText(`${account.username} (Administrador)`)).toBeVisible();
    await expect(page.getByRole('button', { name: 'Votantes' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Carga masiva' })).toBeVisible();

    await signOut(page);
    // The session is gone: reloading the page does not show the console again.
    await page.reload();
    await expect(page.getByRole('button', { name: 'Ingresar' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Cerrar sesión' })).toHaveCount(0);
  });
});
