import { FOOD_CATALOG } from '../../features/nutrition/data-access/food-catalog';
import { allergensIn, recognizeAllergen } from './allergens';

describe('Dictionnaire des allergies', () => {
  it('reconnait les facons courantes de l ecrire, fautes comprises', () => {
    expect(recognizeAllergen('intolérance au lactose')?.id).toBe('lactose');
    expect(recognizeAllergen('Intolerance lactose')?.id).toBe('lactose');
    expect(recognizeAllergen('istamine')?.id).toBe('histamine');
    expect(recognizeAllergen('Histamine')?.id).toBe('histamine');
    expect(recognizeAllergen('glutten')?.id).toBe('gluten');
    expect(recognizeAllergen('maladie cœliaque')?.id).toBe('gluten');
    expect(recognizeAllergen('Pénicilline')?.id).toBe('medicament');
    expect(recognizeAllergen('kiwi')).toBeNull();
  });

  it('signale les plats concernes par famille', () => {
    expect(allergensIn('Yaourt nature', ['intolérance lactose'])).toEqual(['Lactose']);
    expect(allergensIn('Café au lait', ['Lactose'])).toEqual(['Lactose']);
    expect(allergensIn('Poisson grillé', ['istamine'])).toEqual(['Histamine']);
    expect(allergensIn('Œuf dur', ['oeuf'])).toEqual(['Œuf']);
    expect(allergensIn('Couscous au poisson', ['Gluten', 'Poisson'])).toEqual(['Gluten', 'Poisson']);
  });

  it('ne signale pas a tort', () => {
    expect(allergensIn('Soupe de légumes', ['Lactose', 'Gluten', 'Histamine'])).toEqual([]);
    expect(allergensIn('Épinards', ['Gluten'])).toEqual([]);
    expect(allergensIn('Pomme', ['Pénicilline'])).toEqual([]);
  });

  it('une allergie inconnue est cherchee par son nom', () => {
    expect(allergensIn('Salade de kiwi', ['Kiwi'])).toEqual(['Kiwi']);
  });

  it('le catalogue a des plats sans lactose ni gluten pour chaque repas', () => {
    const safe = FOOD_CATALOG.filter((f) => !allergensIn(f.nom, ['Lactose', 'Gluten']).length);
    for (const m of ['PETIT_DEJEUNER', 'DEJEUNER', 'DINER', 'COLLATION'] as const) {
      expect(safe.filter((f) => f.moments.includes(m)).length).toBeGreaterThan(5);
    }
  });
});
