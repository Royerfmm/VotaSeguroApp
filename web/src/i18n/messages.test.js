import { describe, expect, it } from 'vitest';
import { ApiError } from '../api/httpClient.js';
import { describeError, fieldLabel } from './messages.js';

describe('describeError', () => {
  it('translates API errors by code and never shows the English detail', () => {
    const error = new ApiError(422, { code: 'UNDERAGE_VOTER', detail: 'Voters must be at least 16 years old' });
    expect(describeError(error)).toBe('El votante debe tener al menos 16 años.');
  });

  it('falls back to the HTTP status when the code is unknown', () => {
    expect(describeError(new ApiError(403, null))).toBe('No tiene permiso para realizar esta acción.');
    expect(describeError(new ApiError(503, null))).toBe('Ocurrió un error en el servidor. Intente más tarde.');
  });

  it('uses the user message of local errors', () => {
    expect(describeError({ userMessage: 'Mensaje local' })).toBe('Mensaje local');
    expect(describeError(new Error('boom'))).toBe('Ocurrió un error inesperado. Intente nuevamente.');
  });

  it('translates field names', () => {
    expect(fieldLabel('birthDate')).toBe('Fecha de nacimiento');
    expect(fieldLabel('unknownField')).toBe('unknownField');
  });
});
