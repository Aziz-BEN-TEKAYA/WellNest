import { describe, expect, it } from 'vitest';
import { activityTypeError } from './referential-page';

const valid = { name: 'Marche nordique', intensity: 'MODERATE' as const, metValue: 4.8, suitableForSeniors: true, description: null, categoryId: 1 };

describe('activityTypeError (referentiel MS2)', () => {
  it('accepte un type valide', () => {
    expect(activityTypeError(valid)).toBeNull();
  });

  it('refuse un nom vide, un MET hors 1-20 ou une categorie absente', () => {
    expect(activityTypeError({ ...valid, name: '  ' })).toContain('nom');
    expect(activityTypeError({ ...valid, metValue: 0.5 })).toContain('MET');
    expect(activityTypeError({ ...valid, metValue: 25 })).toContain('MET');
    expect(activityTypeError({ ...valid, categoryId: 0 })).toContain('catégorie');
  });
});
