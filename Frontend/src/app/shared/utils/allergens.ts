/**
 * Dictionnaire des allergies, intolerances et regimes reconnus par l'application.
 * Il relie ce que le senior ecrit dans « Ma sante » (« intolérance au lactose », « istamine »…)
 * aux aliments a surveiller dans « Repas et eau ». C'est une aide a la vigilance, pas un avis medical.
 */
export interface AllergenRule {
  id: string;
  /** Nom propose a l'enregistrement dans le dossier. */
  name: string;
  /** Ce que la regle surveille, en clair. */
  kind: string;
  /** Facons de l'ecrire (normalisees : minuscules, sans accents). */
  aliases: string[];
  /** Debuts de mots ou expressions reperes dans le nom d'un aliment ; vide = non verifiable dans les repas. */
  foods: string[];
  /** Exemples montres au senior. */
  examples: string[];
}

export const ALLERGEN_RULES: AllergenRule[] = [
  {
    id: 'lactose', name: 'Lactose', kind: 'intolérance au lactose',
    aliases: ['lactose', 'lait', 'laitier', 'laitiers', 'produits laitiers', 'proteines de lait', 'plv'],
    foods: ['lait', 'yaourt', 'fromage', 'beurre', 'creme', 'cereales et lait', 'porridge', 'croissant', 'gateau', 'puree', 'assida', 'bouillie', 'gratin', 'pizza'],
    examples: ['lait', 'yaourt', 'fromage', 'beurre', 'crème'],
  },
  {
    id: 'gluten', name: 'Gluten', kind: 'gluten (blé, orge, seigle)',
    aliases: ['gluten', 'ble', 'celiaque', 'coeliaque', 'maladie coeliaque', 'orge', 'seigle'],
    foods: ['pain', 'baguette', 'tabouna', 'tartine', 'croissant', 'msemen', 'mlewi', 'bambalouni', 'couscous', 'semoule', 'pates', 'makrouna', 'spaghetti', 'pizza', 'brik', 'fricasse', 'sandwich', 'cereales', 'biscuits', 'gateau', 'makroud', 'baklawa', 'ghraiba', 'bjawia', 'porridge', 'chorba frik', 'bsissa', 'lablabi'],
    examples: ['pain', 'couscous', 'pâtes', 'biscuits'],
  },
  {
    id: 'histamine', name: 'Histamine', kind: 'intolérance à l’histamine',
    aliases: ['histamine', 'istamine', 'histaminique', 'histaminose'],
    foods: ['fromage', 'poisson', 'thon', 'sardines', 'fruits de mer', 'merguez', 'tomate', 'ojja', 'chakchouka', 'mechouia', 'salade tunisienne', 'pizza', 'orange', 'clementines', 'banane'],
    examples: ['fromages', 'poisson, thon', 'tomate', 'merguez'],
  },
  {
    id: 'arachide', name: 'Arachide', kind: 'arachide (cacahuète)',
    aliases: ['arachide', 'arachides', 'cacahuete', 'cacahuetes', 'cacahouete'],
    foods: ['arachide', 'cacahuete', 'cacahouete'],
    examples: ['cacahuètes', 'beurre d’arachide'],
  },
  {
    id: 'fruits-a-coque', name: 'Fruits à coque', kind: 'fruits à coque',
    aliases: ['fruits a coque', 'fruit a coque', 'noix', 'amande', 'amandes', 'noisette', 'noisettes', 'pistache', 'pistaches'],
    foods: ['amande', 'noix', 'noisette', 'pistache', 'fruits secs', 'baklawa', 'bjawia', 'assida zgougou'],
    examples: ['amandes', 'noix', 'baklawa'],
  },
  {
    id: 'oeuf', name: 'Œuf', kind: 'œuf',
    aliases: ['oeuf', 'oeufs'],
    foods: ['oeuf', 'omelette', 'brik', 'ojja', 'chakchouka', 'tajine', 'kafteji', 'fricasse', 'gateau'],
    examples: ['œufs', 'omelette', 'brik', 'ojja'],
  },
  {
    id: 'poisson', name: 'Poisson', kind: 'poisson',
    aliases: ['poisson', 'poissons'],
    foods: ['poisson', 'thon', 'sardines'],
    examples: ['poisson', 'thon', 'sardines'],
  },
  {
    id: 'fruits-de-mer', name: 'Fruits de mer', kind: 'fruits de mer et crustacés',
    aliases: ['fruits de mer', 'crustace', 'crustaces', 'crevette', 'crevettes', 'moule', 'moules', 'mollusques'],
    foods: ['fruits de mer', 'crevette', 'moule'],
    examples: ['crevettes', 'moules'],
  },
  {
    id: 'sesame', name: 'Sésame', kind: 'sésame',
    aliases: ['sesame'],
    foods: ['sesame', 'bjawia'],
    examples: ['graines de sésame'],
  },
  {
    id: 'medicament', name: '', kind: 'médicament',
    aliases: ['penicilline', 'amoxicilline', 'antibiotique', 'antibiotiques', 'aspirine', 'ibuprofene', 'sulfamide', 'sulfamides', 'codeine', 'anti inflammatoire', 'anti inflammatoires'],
    foods: [],
    examples: [],
  },
];

/** Minuscules sans accents ni ponctuation : « Œuf dur » et « oeuf dur » se retrouvent. */
export function normalizeText(text: string): string {
  return text
    .toLocaleLowerCase('fr')
    .replace(/œ/g, 'oe')
    .replace(/æ/g, 'ae')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-z0-9 ]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

/** Le texte contient le mot ou l'expression au debut d'un mot (« pain » dans « pain complet », pas dans « epinards »). */
export function hasWordStart(text: string, term: string): boolean {
  return ` ${text}`.includes(` ${term}`);
}

export function distance(a: string, b: string): number {
  const row = Array.from({ length: b.length + 1 }, (_, j) => j);
  for (let i = 1; i <= a.length; i++) {
    let prev = row[0];
    row[0] = i;
    for (let j = 1; j <= b.length; j++) {
      const tmp = row[j];
      row[j] = Math.min(row[j] + 1, row[j - 1] + 1, prev + (a[i - 1] === b[j - 1] ? 0 : 1));
      prev = tmp;
    }
  }
  return row[b.length];
}

/** Reconnait l'allergie ecrite par le senior, y compris avec une petite faute (« lactos », « glutten »). */
export function recognizeAllergen(text: string): AllergenRule | null {
  const t = normalizeText(text);
  if (!t) return null;
  const exact = ALLERGEN_RULES.find((r) => r.aliases.some((a) => hasWordStart(t, a)));
  if (exact) return exact;
  const words = t.split(' ').filter((w) => w.length >= 5);
  return (
    ALLERGEN_RULES.find((r) =>
      r.aliases.some((a) => !a.includes(' ') && words.some((w) => distance(w, a) <= (a.length >= 8 ? 2 : 1))),
    ) ?? null
  );
}

/**
 * Les allergies declarees que contient un aliment : par famille quand l'allergie est reconnue,
 * sinon par son nom (« kiwi » dans « salade de kiwi »).
 */
export function allergensIn(foodName: string, declared: string[]): string[] {
  const food = normalizeText(foodName);
  const found: string[] = [];
  for (const allergy of declared) {
    const rule = recognizeAllergen(allergy);
    const terms = rule ? rule.foods : [normalizeText(allergy)];
    const label = rule?.name || allergy;
    if (terms.some((term) => term && hasWordStart(food, term)) && !found.includes(label)) found.push(label);
  }
  return found;
}
