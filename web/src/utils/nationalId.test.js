import { describe, expect, it } from 'vitest';
import { isValidNationalId } from './nationalId.js';

describe('isValidNationalId', () => {
  it.each(['1712345675', '0912345675', '0102030400'])('accepts %s', (value) => {
    expect(isValidNationalId(value)).toBe(true);
  });

  it.each(['1712345676', '2512345678', '1772345675', '171234567', 'abcdefghij', '', undefined])(
    'rejects %s',
    (value) => {
      expect(isValidNationalId(value)).toBe(false);
    },
  );
});
