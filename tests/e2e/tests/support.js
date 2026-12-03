// Shared helpers of the end-to-end tests.
import { expect } from '@playwright/test';

export const account = {
  username: process.env.QA_TEST_USERNAME || 'qa-automation',
  password: process.env.QA_TEST_PASSWORD || '',
};

// An unset GitHub variable arrives as an empty string, so empty values fall back to the default too.
export const testEmail = process.env.QA_TEST_EMAIL || 'qa-automation@example.com';

/** Valid but random Ecuadorian national id (cedula): province, third digit below 6 and check digit. */
export function randomNationalId() {
  const province = String(1 + Math.floor(Math.random() * 24)).padStart(2, '0');
  let digits = province + String(Math.floor(Math.random() * 6));
  while (digits.length < 9) {
    digits += String(Math.floor(Math.random() * 10));
  }
  const coefficients = [2, 1, 2, 1, 2, 1, 2, 1, 2];
  const sum = coefficients.reduce((total, coefficient, index) => {
    const product = Number(digits[index]) * coefficient;
    return total + (product > 9 ? product - 9 : product);
  }, 0);
  return digits + String((10 - (sum % 10)) % 10);
}

/**
 * Types a value into a React input without the value showing up in the report: a regular fill() step is listed
 * in the report with its text, and the reports of the pipeline are public.
 */
async function typeSecret(input, value) {
  await input.evaluate((element, text) => {
    const setValue = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
    setValue.call(element, text);
    element.dispatchEvent(new Event('input', { bubbles: true }));
  }, value);
}

/**
 * Signs in through the login form and waits for the console or for an error message. The reports of the
 * pipeline are public, so the real password is cleared from the form whenever the sign-in does not get through:
 * the page snapshot attached to a failed test never shows it.
 */
export async function signIn(page, password = account.password) {
  await page.goto('/');
  await page.getByLabel('Usuario').fill(account.username);
  await typeSecret(page.getByLabel('Contraseña'), password);
  await page.getByRole('button', { name: 'Ingresar' }).click();
  try {
    await expect(page.getByRole('button', { name: 'Cerrar sesión' }).or(page.getByRole('alert'))).toBeVisible();
  } finally {
    const field = page.getByLabel('Contraseña');
    if (password === account.password && await field.count() > 0) {
      await field.fill('');
    }
  }
}

/** Signs out and waits until the server ended the session, so the next sign-in is not rejected. */
export async function signOut(page) {
  const logout = page.waitForResponse((response) => response.url().endsWith('/v1/auth/logout'));
  await page.getByRole('button', { name: 'Cerrar sesión' }).click();
  await expect(page.getByRole('button', { name: 'Ingresar' })).toBeVisible();
  expect((await logout).status()).toBe(204);
}
