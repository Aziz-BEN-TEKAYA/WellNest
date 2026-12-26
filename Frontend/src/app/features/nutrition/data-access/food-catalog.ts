import type { MealType } from './nutrition.data';

/** Plat ou aliment courant : calories pour une portion normale (estimation, pas une mesure). */
export interface Food {
  nom: string;
  kcal: number;
  moments: MealType[];
}

/** Element choisi dans le formulaire (du catalogue, des habitudes ou ecrit librement). */
export interface PickedFood {
  nom: string;
  kcal: number;
  /** Vrai quand les calories sont une estimation par defaut (plat absent du catalogue). */
  estimated: boolean;
}

export type Portion = 'PETITE' | 'NORMALE' | 'GRANDE';
export const PORTION_FACTOR: Record<Portion, number> = { PETITE: 0.7, NORMALE: 1, GRANDE: 1.3 };

/** Calories retenues pour un plat ecrit librement, selon le repas. */
export const FREE_KCAL: Record<MealType, number> = { PETIT_DEJEUNER: 150, DEJEUNER: 300, DINER: 250, COLLATION: 100 };

const PD: MealType[] = ['PETIT_DEJEUNER'];
const REPAS: MealType[] = ['DEJEUNER', 'DINER'];
const COLL: MealType[] = ['COLLATION'];
const PD_COLL: MealType[] = ['PETIT_DEJEUNER', 'COLLATION'];
const FRUIT: MealType[] = ['PETIT_DEJEUNER', 'DEJEUNER', 'DINER', 'COLLATION'];

/**
 * Catalogue des plats proposes dans « Repas et eau » : cuisine tunisienne et repas du quotidien.
 * Valeurs moyennes pour une portion normale d'adulte age, arrondies : elles servent d'estimation.
 */
export const FOOD_CATALOG: Food[] = [
  // Petit-dejeuner
  { nom: 'Café au lait', kcal: 90, moments: PD_COLL },
  { nom: 'Café noir', kcal: 5, moments: PD_COLL },
  { nom: 'Thé à la menthe', kcal: 60, moments: PD_COLL },
  { nom: 'Thé nature', kcal: 5, moments: PD_COLL },
  { nom: 'Verre de lait', kcal: 110, moments: PD_COLL },
  { nom: "Jus d'orange", kcal: 90, moments: PD_COLL },
  { nom: 'Pain complet', kcal: 160, moments: PD },
  { nom: 'Baguette', kcal: 180, moments: PD },
  { nom: 'Tabouna', kcal: 200, moments: [...PD, ...REPAS] },
  { nom: 'Tartine beurre et confiture', kcal: 250, moments: PD },
  { nom: "Pain à l'huile d'olive", kcal: 250, moments: PD },
  { nom: 'Miel', kcal: 65, moments: PD },
  { nom: 'Confiture', kcal: 50, moments: PD },
  { nom: 'Fromage frais', kcal: 90, moments: [...PD, ...COLL] },
  { nom: 'Fromage', kcal: 110, moments: [...PD, ...REPAS] },
  { nom: 'Œuf dur', kcal: 80, moments: [...PD, ...REPAS] },
  { nom: 'Omelette', kcal: 190, moments: [...PD, ...REPAS] },
  { nom: 'Yaourt nature', kcal: 60, moments: FRUIT },
  { nom: 'Yaourt aux fruits', kcal: 110, moments: FRUIT },
  { nom: 'Céréales et lait', kcal: 220, moments: PD },
  { nom: 'Porridge aux pommes', kcal: 250, moments: PD },
  { nom: 'Bsissa', kcal: 250, moments: PD },
  { nom: 'Bouillie de semoule', kcal: 200, moments: PD },
  { nom: 'Dattes', kcal: 70, moments: PD_COLL },
  { nom: 'Croissant', kcal: 230, moments: PD },
  { nom: 'Msemen', kcal: 250, moments: PD_COLL },
  { nom: 'Mlewi', kcal: 300, moments: PD_COLL },
  { nom: 'Bambalouni', kcal: 300, moments: PD_COLL },

  // Dejeuner et diner
  { nom: 'Couscous au poulet', kcal: 550, moments: REPAS },
  { nom: 'Couscous au poisson', kcal: 500, moments: REPAS },
  { nom: "Couscous à l'agneau", kcal: 620, moments: REPAS },
  { nom: 'Couscous aux légumes', kcal: 420, moments: REPAS },
  { nom: 'Lablabi', kcal: 450, moments: REPAS },
  { nom: 'Chorba frik', kcal: 250, moments: REPAS },
  { nom: 'Soupe de légumes', kcal: 150, moments: REPAS },
  { nom: 'Soupe de lentilles', kcal: 280, moments: REPAS },
  { nom: 'Ojja aux merguez', kcal: 450, moments: REPAS },
  { nom: 'Ojja aux légumes', kcal: 300, moments: REPAS },
  { nom: 'Salade méchouia', kcal: 150, moments: REPAS },
  { nom: 'Salade tunisienne', kcal: 120, moments: REPAS },
  { nom: 'Salade verte', kcal: 60, moments: REPAS },
  { nom: 'Salade de riz', kcal: 350, moments: REPAS },
  { nom: 'Kafteji', kcal: 400, moments: REPAS },
  { nom: "Brik à l'œuf", kcal: 300, moments: REPAS },
  { nom: 'Tajine tunisien', kcal: 300, moments: REPAS },
  { nom: 'Makrouna au poulet', kcal: 550, moments: REPAS },
  { nom: 'Pâtes à la sauce tomate', kcal: 450, moments: REPAS },
  { nom: 'Riz au poulet', kcal: 500, moments: REPAS },
  { nom: 'Riz blanc', kcal: 250, moments: REPAS },
  { nom: 'Poisson grillé', kcal: 220, moments: REPAS },
  { nom: 'Poisson grillé, riz et carottes', kcal: 450, moments: REPAS },
  { nom: 'Poulet rôti', kcal: 300, moments: REPAS },
  { nom: 'Poulet aux légumes et semoule', kcal: 500, moments: REPAS },
  { nom: 'Escalope de dinde', kcal: 220, moments: REPAS },
  { nom: "Viande d'agneau grillée", kcal: 350, moments: REPAS },
  { nom: 'Boulettes de viande à la sauce tomate', kcal: 400, moments: REPAS },
  { nom: 'Mloukhia', kcal: 450, moments: REPAS },
  { nom: 'Marka jelbana', kcal: 380, moments: REPAS },
  { nom: 'Loubia', kcal: 400, moments: REPAS },
  { nom: 'Kammounia', kcal: 450, moments: REPAS },
  { nom: 'Pommes de terre vapeur', kcal: 150, moments: REPAS },
  { nom: 'Purée de pommes de terre', kcal: 200, moments: REPAS },
  { nom: 'Légumes vapeur', kcal: 80, moments: REPAS },
  { nom: 'Haricots verts', kcal: 60, moments: REPAS },
  { nom: 'Lentilles', kcal: 230, moments: REPAS },
  { nom: 'Pois chiches', kcal: 250, moments: REPAS },
  { nom: 'Omelette aux herbes', kcal: 200, moments: REPAS },
  { nom: 'Sandwich au thon', kcal: 450, moments: REPAS },
  { nom: 'Fricassé', kcal: 300, moments: [...REPAS, ...COLL] },
  { nom: 'Pizza', kcal: 280, moments: REPAS },
  { nom: 'Pain', kcal: 130, moments: REPAS },
  { nom: 'Fromage blanc', kcal: 100, moments: [...REPAS, ...COLL] },
  { nom: 'Spaghetti aux fruits de mer', kcal: 500, moments: REPAS },
  { nom: 'Chakchouka', kcal: 280, moments: REPAS },
  { nom: 'Salade de pommes de terre', kcal: 220, moments: REPAS },
  { nom: 'Bouillon de poulet', kcal: 120, moments: REPAS },
  { nom: 'Sardines grillées', kcal: 250, moments: REPAS },
  { nom: 'Steak haché et légumes', kcal: 400, moments: REPAS },
  { nom: 'Gratin de légumes', kcal: 280, moments: REPAS },
  { nom: 'Riz au lait', kcal: 200, moments: COLL },

  // Fruits (a tout moment)
  { nom: 'Pomme', kcal: 80, moments: FRUIT },
  { nom: 'Orange', kcal: 60, moments: FRUIT },
  { nom: 'Banane', kcal: 100, moments: FRUIT },
  { nom: 'Poire', kcal: 80, moments: FRUIT },
  { nom: 'Raisin', kcal: 100, moments: FRUIT },
  { nom: 'Pastèque', kcal: 60, moments: FRUIT },
  { nom: 'Melon', kcal: 50, moments: FRUIT },
  { nom: 'Figues', kcal: 70, moments: FRUIT },
  { nom: 'Clémentines', kcal: 70, moments: FRUIT },
  { nom: 'Salade de fruits', kcal: 120, moments: FRUIT },
  { nom: 'Salade de fruits frais', kcal: 120, moments: FRUIT },
  { nom: 'Compote de pommes', kcal: 80, moments: FRUIT },

  // Collation et douceurs
  { nom: 'Yaourt aux amandes', kcal: 150, moments: COLL },
  { nom: 'Amandes', kcal: 170, moments: COLL },
  { nom: 'Noix', kcal: 180, moments: COLL },
  { nom: 'Fruits secs', kcal: 150, moments: COLL },
  { nom: 'Biscuits', kcal: 150, moments: COLL },
  { nom: 'Thé et biscuits', kcal: 160, moments: COLL },
  { nom: 'Gâteau maison', kcal: 300, moments: COLL },
  { nom: 'Makroud', kcal: 150, moments: COLL },
  { nom: 'Baklawa', kcal: 180, moments: COLL },
  { nom: 'Ghraïba', kcal: 120, moments: COLL },
  { nom: 'Bjawia', kcal: 160, moments: COLL },
  { nom: 'Assida zgougou', kcal: 350, moments: COLL },
];

/** Minuscules sans accents ni ponctuation : « Œuf dur » et « oeuf dur » se retrouvent. */
export function normalize(text: string): string {
  return text
    .toLocaleLowerCase('fr')
    .replace(/œ/g, 'oe')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-z0-9 ]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

const BY_NAME = new Map(FOOD_CATALOG.map((f) => [normalize(f.nom), f]));

export function findFood(nom: string): Food | undefined {
  return BY_NAME.get(normalize(nom));
}

/**
 * Les plats d'un repas donne : d'abord ceux qui lui sont propres (couscous au dejeuner), puis ceux
 * qui conviennent aussi a d'autres moments (fruits, yaourt, pain), chacun dans l'ordre du catalogue.
 */
export function foodsFor(moment: MealType): Food[] {
  const own = (f: Food) => (f.moments[0] === moment || (moment === 'DINER' && f.moments[0] === 'DEJEUNER') ? 0 : 1);
  return FOOD_CATALOG.filter((f) => f.moments.includes(moment)).sort((a, b) => own(a) - own(b));
}

/**
 * Recherche : les noms qui commencent par le texte d'abord, puis ceux dont un mot commence par lui,
 * puis ceux qui le contiennent. Les plats du repas choisi passent devant a egalite.
 */
export function searchFoods(query: string, moment: MealType, limit = 8): Food[] {
  const q = normalize(query);
  if (q.length < 2) return [];
  const rank = (f: Food): number => {
    const n = normalize(f.nom);
    const base = n.startsWith(q) ? 0 : n.split(' ').some((w) => w.startsWith(q)) ? 1 : n.includes(q) ? 2 : -1;
    return base < 0 ? -1 : base * 2 + (f.moments.includes(moment) ? 0 : 1);
  };
  return FOOD_CATALOG.map((f) => ({ f, r: rank(f) }))
    .filter((x) => x.r >= 0)
    .sort((a, b) => a.r - b.r)
    .slice(0, limit)
    .map((x) => x.f);
}

/** Un plat choisi : calories du catalogue, sinon l'estimation par defaut du repas. */
export function pick(nom: string, moment: MealType): PickedFood {
  const known = findFood(nom);
  const clean = nom.trim().replace(/\s+/g, ' ');
  return known
    ? { nom: known.nom, kcal: known.kcal, estimated: false }
    : { nom: clean.charAt(0).toUpperCase() + clean.slice(1), kcal: FREE_KCAL[moment], estimated: true };
}

/** « Couscous au poulet, salade verte et orange ». */
export function mealName(foods: PickedFood[]): string {
  const names = foods.map((f, i) => (i === 0 ? f.nom : f.nom.charAt(0).toLowerCase() + f.nom.slice(1)));
  if (names.length <= 1) return names[0] ?? '';
  return `${names.slice(0, -1).join(', ')} et ${names[names.length - 1]}`;
}

/** Calories de chaque plat pour la portion choisie, arrondies a 10 kcal. */
export function portionKcal(foods: PickedFood[], portion: Portion): number[] {
  return foods.map((f) => Math.round((f.kcal * PORTION_FACTOR[portion]) / 10) * 10);
}

/** Le repas qui correspond a l'heure : petit-dejeuner avant 11 h, dejeuner jusqu'a 15 h, collation jusqu'a 18 h 30. */
export function momentAt(date: Date): MealType {
  const h = date.getHours() + date.getMinutes() / 60;
  if (h < 11) return 'PETIT_DEJEUNER';
  if (h < 15) return 'DEJEUNER';
  if (h < 18.5) return 'COLLATION';
  return 'DINER';
}

/** Plats les plus souvent manges, tires de l'historique (les plus frequents d'abord, puis les plus recents). */
export function usualFoods(history: { date: string; aliments: { nom: string; calories?: number | null }[] }[], limit = 8): PickedFood[] {
  const stats = new Map<string, { nom: string; count: number; last: string; kcal: number | null }>();
  for (const meal of history) {
    for (const a of meal.aliments) {
      const key = normalize(a.nom);
      if (!key) continue;
      const s = stats.get(key) ?? { nom: a.nom, count: 0, last: '', kcal: null };
      s.count += 1;
      if (meal.date >= s.last) {
        s.last = meal.date;
        s.nom = a.nom;
      }
      if (a.calories) s.kcal = a.calories;
      stats.set(key, s);
    }
  }
  return [...stats.values()]
    .sort((a, b) => b.count - a.count || b.last.localeCompare(a.last))
    .slice(0, limit)
    .map((s) => {
      const known = findFood(s.nom);
      return known
        ? { nom: known.nom, kcal: known.kcal, estimated: false }
        : { nom: s.nom, kcal: s.kcal ?? FREE_KCAL.DEJEUNER, estimated: !s.kcal };
    });
}
