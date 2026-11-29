import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach, vi } from 'vitest';
import { clearCatalogCache } from '../api/catalogApi.js';

afterEach(() => {
  cleanup();
  localStorage.clear();
  clearCatalogCache();
  vi.restoreAllMocks();
});
