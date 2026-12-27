import { describe, expect, it } from 'vitest';
import { latestAdvice } from './nutrition.data';

describe('latestAdvice (conseils du jour de MS1)', () => {
  it('garde le conseil le plus recent de chaque categorie et ignore les conseils vides', () => {
    const list = latestAdvice([
      { id: 'a', categorie: 'HYDRATATION', contenu: 'Buvez un verre', dateCreation: '2026-12-20' },
      { id: 'b', categorie: 'HYDRATATION', contenu: 'Buvez encore', dateCreation: '2026-12-27' },
      { id: 'c', categorie: 'EFFORT', contenu: '  ', dateCreation: '2026-12-27' },
      { id: 'd', categorie: 'NUTRITION', contenu: 'Moins de sel', dateCreation: '2026-12-26' },
    ]);
    expect(list.map((a) => a.id)).toEqual(['b', 'd']);
  });
});
