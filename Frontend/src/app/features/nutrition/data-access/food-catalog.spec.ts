import { FOOD_CATALOG, foodsFor, mealName, momentAt, normalize, pick, portionKcal, searchFoods, usualFoods } from './food-catalog';

describe('Catalogue de plats', () => {
  it('a beaucoup de choix, sans doublon', () => {
    expect(FOOD_CATALOG.length).toBeGreaterThanOrEqual(100);
    expect(new Set(FOOD_CATALOG.map((f) => normalize(f.nom))).size).toBe(FOOD_CATALOG.length);
    expect(FOOD_CATALOG.every((f) => f.kcal > 0 && f.moments.length > 0)).toBe(true);
  });

  it('cherche sans tenir compte des accents ni des majuscules', () => {
    expect(searchFoods('cous', 'DEJEUNER').map((f) => f.nom)).toContain('Couscous au poulet');
    expect(searchFoods('oeuf', 'PETIT_DEJEUNER').map((f) => f.nom)).toContain('Œuf dur');
    expect(searchFoods('MECHOUIA', 'DINER')[0].nom).toBe('Salade méchouia');
    expect(searchFoods('c', 'DINER')).toEqual([]);
  });

  it('un plat inconnu garde le texte et prend l estimation du repas', () => {
    expect(pick('couscous au poulet', 'DEJEUNER')).toEqual({ nom: 'Couscous au poulet', kcal: 550, estimated: false });
    expect(pick('  gratin de  courgettes ', 'DINER')).toEqual({ nom: 'Gratin de courgettes', kcal: 250, estimated: true });
  });

  it('fabrique le nom du repas et les calories selon la portion', () => {
    const foods = [pick('Couscous au poulet', 'DEJEUNER'), pick('Salade verte', 'DEJEUNER'), pick('Orange', 'DEJEUNER')];
    expect(mealName(foods)).toBe('Couscous au poulet, salade verte et orange');
    expect(mealName(foods.slice(0, 1))).toBe('Couscous au poulet');
    expect(portionKcal(foods, 'NORMALE')).toEqual([550, 60, 60]);
    expect(portionKcal(foods, 'PETITE')).toEqual([390, 40, 40]);
  });

  it('met d abord les plats propres au repas choisi', () => {
    expect(foodsFor('DINER')[0].nom).toBe('Couscous au poulet');
    expect(foodsFor('PETIT_DEJEUNER')[0].nom).toBe('Café au lait');
    expect(foodsFor('COLLATION').slice(0, 3).map((f) => f.nom)).not.toContain('Café au lait');
  });

  it("choisit le repas selon l'heure", () => {
    expect(momentAt(new Date(2026, 11, 26, 8, 0))).toBe('PETIT_DEJEUNER');
    expect(momentAt(new Date(2026, 11, 26, 13, 0))).toBe('DEJEUNER');
    expect(momentAt(new Date(2026, 11, 26, 17, 0))).toBe('COLLATION');
    expect(momentAt(new Date(2026, 11, 26, 20, 0))).toBe('DINER');
  });

  it('les plats habituels : les plus frequents d abord', () => {
    const usual = usualFoods([
      { date: '2026-12-20', aliments: [{ nom: 'Lablabi', calories: 450 }, { nom: 'Pain', calories: 130 }] },
      { date: '2026-12-22', aliments: [{ nom: 'lablabi', calories: 450 }] },
      { date: '2026-12-24', aliments: [{ nom: 'Gratin maison', calories: 320 }] },
    ]);
    expect(usual.map((f) => f.nom)).toEqual(['Lablabi', 'Gratin maison', 'Pain']);
    expect(usual[1]).toEqual({ nom: 'Gratin maison', kcal: 320, estimated: false });
  });
});
