/** Catalog answers of the voting district service used by the form tests. */
export const PROVINCES = [{ code: '17', name: 'Pichincha' }, { code: '09', name: 'Guayas' }];
export const CANTONS = [{ code: '1701', name: 'Quito' }, { code: '1705', name: 'Rumiñahui' }];
export const PARISHES = [{ code: '170150', name: 'Quito', type: 'URBAN' }];
export const FACULTIES = [{ code: 'FICA', name: 'Facultad de Ingeniería y Ciencias Aplicadas' }];

/** fetchMock handler that answers every catalog request. */
export function catalogHandler(url) {
  if (url.endsWith('/v1/provinces')) return { body: PROVINCES };
  if (url.endsWith('/v1/provinces/17/cantons')) return { body: CANTONS };
  if (url.endsWith('/v1/cantons/1701/parishes')) return { body: PARISHES };
  if (url.endsWith('/v1/parishes/170150')) {
    return { body: { ...PARISHES[0], canton: { code: '1701', name: 'Quito' }, province: { code: '17', name: 'Pichincha' } } };
  }
  if (url.endsWith('/v1/faculties')) return { body: FACULTIES };
  return undefined;
}
