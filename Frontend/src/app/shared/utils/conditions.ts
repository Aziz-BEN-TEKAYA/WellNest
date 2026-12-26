import { distance, hasWordStart, normalizeText } from './allergens';

/**
 * Dictionnaire des antecedents medicaux courants chez les seniors.
 * Il relie ce que le senior ecrit dans « Mes antecedents » (« diabète type 2 », « tention »,
 * « opération de la hanche en 2019 »…) aux plats a surveiller et aux precautions pour l'activite.
 * C'est une aide a la vigilance, pas un avis medical : le senior garde le dernier mot.
 */
export type ConditionIntensity = 'LOW' | 'MODERATE';

export interface ConditionRule {
  id: string;
  /** Nom propose a l'enregistrement (quand le senior a ecrit un seul mot, avec une faute par exemple). */
  name: string;
  /** Ce que la regle reconnait, en clair. */
  kind: string;
  /** Facons de l'ecrire (normalisees : minuscules, sans accents). */
  aliases: string[];
  /** Plats a surveiller dans « Repas et eau ». */
  meals?: { why: string; foods: string[]; examples: string[] };
  /** Precautions pour l'activite : effort maximum conseille et conseil affiche. */
  activity?: { maxIntensity?: ConditionIntensity; advice: string };
}

const SALTY = ['merguez', 'fromage', 'sandwich', 'pizza', 'fricasse', 'kafteji', 'brik', 'lablabi', 'sardines', 'thon'];
const FATTY = ['merguez', 'fromage', 'beurre', 'croissant', 'bambalouni', 'mlewi', 'msemen', 'brik', 'fricasse',
  'kafteji', 'pizza', 'viande d agneau', 'couscous a l agneau', 'baklawa', 'makroud', 'kammounia'];
const SWEET = ['miel', 'confiture', 'tartine beurre et confiture', 'dattes', 'gateau', 'makroud', 'baklawa', 'ghraiba',
  'bjawia', 'assida', 'bambalouni', 'jus d orange', 'riz au lait', 'biscuits', 'the et biscuits', 'croissant',
  'yaourt aux fruits', 'cereales', 'bsissa', 'the a la menthe', 'salade de fruits', 'compote', 'raisin'];

export const CONDITION_RULES: ConditionRule[] = [
  {
    id: 'diabete', name: 'Diabète', kind: 'diabète',
    aliases: ['diabete', 'diabetique', 'diabet', 'glycemie elevee', 'hyperglycemie', 'insulino'],
    meals: { why: 'sucré', foods: SWEET, examples: ['miel', 'dattes', 'gâteaux', 'jus de fruits'] },
    activity: { advice: 'Gardez une collation sucrée sur vous pendant l’activité.' },
  },
  {
    id: 'hypertension', name: 'Hypertension', kind: 'tension artérielle élevée',
    aliases: ['hypertension', 'tension', 'tension elevee', 'tension arterielle', 'hta', 'hypertendu', 'hypertendue'],
    meals: { why: 'salé', foods: SALTY, examples: ['merguez', 'fromage', 'sandwichs', 'brik'] },
    activity: { maxIntensity: 'MODERATE', advice: 'Évitez les efforts brusques et intenses.' },
  },
  {
    id: 'cholesterol', name: 'Cholestérol', kind: 'cholestérol',
    aliases: ['cholesterol', 'hypercholesterolemie', 'triglycerides', 'dyslipidemie'],
    meals: { why: 'gras', foods: FATTY, examples: ['fritures', 'merguez', 'fromage', 'viennoiseries'] },
  },
  {
    id: 'coeur', name: 'Maladie cardiaque', kind: 'problème cardiaque',
    aliases: ['cardiaque', 'coeur', 'infarctus', 'insuffisance cardiaque', 'angine de poitrine', 'angor', 'pontage',
      'stent', 'arythmie', 'fibrillation', 'pacemaker', 'stimulateur cardiaque'],
    meals: { why: 'salé', foods: SALTY, examples: ['merguez', 'fromage', 'sandwichs'] },
    activity: { maxIntensity: 'LOW', advice: 'Effort doux seulement ; arrêtez-vous si vous êtes essoufflé(e).' },
  },
  {
    id: 'avc', name: 'AVC', kind: 'accident vasculaire cérébral',
    aliases: ['avc', 'accident vasculaire', 'attaque cerebrale'],
    meals: { why: 'salé', foods: SALTY, examples: ['merguez', 'fromage', 'sandwichs'] },
    activity: { maxIntensity: 'LOW', advice: 'Effort doux, de préférence accompagné(e).' },
  },
  {
    id: 'reins', name: 'Insuffisance rénale', kind: 'problème aux reins',
    aliases: ['insuffisance renale', 'renale', 'renal', 'reins', 'rein', 'dialyse'],
    meals: {
      why: 'riche en sel ou en potassium',
      foods: [...SALTY, 'banane', 'orange', 'dattes', 'fruits secs', 'pommes de terre', 'puree', 'pois chiches', 'lentilles', 'loubia'],
      examples: ['banane', 'fruits secs', 'pommes de terre', 'plats salés'],
    },
  },
  {
    id: 'articulations', name: 'Arthrose', kind: 'articulations fragiles (arthrose, prothèse, opération)',
    aliases: ['arthrose', 'arthrite', 'polyarthrite', 'genou', 'genoux', 'hanche', 'prothese', 'rhumatisme', 'menisque'],
    activity: { maxIntensity: 'MODERATE', advice: 'Préférez les activités sans choc : gym sur chaise, vélo d’appartement, marche lente.' },
  },
  {
    id: 'osteoporose', name: 'Ostéoporose', kind: 'os fragiles',
    aliases: ['osteoporose', 'fracture', 'fractures', 'os fragiles'],
    activity: { maxIntensity: 'MODERATE', advice: 'Faites les exercices d’équilibre près d’un appui pour éviter les chutes.' },
  },
  {
    id: 'chutes', name: 'Chutes', kind: 'chutes ou vertiges',
    aliases: ['chute', 'chutes', 'vertige', 'vertiges', 'desequilibre', 'tombe', 'tombee'],
    activity: { maxIntensity: 'MODERATE', advice: 'Gardez un appui à portée de main (chaise, rampe).' },
  },
  {
    id: 'respiration', name: 'Asthme', kind: 'problème respiratoire',
    aliases: ['asthme', 'asthmatique', 'bpco', 'insuffisance respiratoire', 'bronchite chronique', 'emphyseme', 'essoufflement'],
    activity: { maxIntensity: 'MODERATE', advice: 'Gardez votre traitement sur vous et faites des pauses.' },
  },
  {
    id: 'estomac', name: 'Reflux', kind: 'estomac sensible (reflux, gastrite, ulcère)',
    aliases: ['reflux', 'gastrite', 'ulcere', 'brulures d estomac', 'hernie hiatale'],
    meals: { why: 'irritant (épicé, acide ou café)', foods: ['merguez', 'ojja', 'chakchouka', 'harissa', 'cafe', 'orange', 'jus d orange', 'mechouia', 'lablabi'], examples: ['plats épicés', 'café', 'agrumes'] },
  },
  {
    id: 'goutte', name: 'Goutte', kind: 'goutte (acide urique)',
    aliases: ['goutte', 'acide urique', 'hyperuricemie'],
    meals: { why: 'riche en purines', foods: ['sardines', 'fruits de mer', 'thon', 'viande d agneau', 'couscous a l agneau', 'merguez', 'lentilles'], examples: ['sardines', 'fruits de mer', 'viande rouge'] },
  },
];

/** Tous les antecedents reconnus dans un texte (« diabète et tension » -> deux regles). */
export function recognizeConditions(text: string): ConditionRule[] {
  const t = normalizeText(text);
  if (!t) return [];
  const words = t.split(' ').filter((w) => w.length >= 5);
  return CONDITION_RULES.filter(
    (r) =>
      r.aliases.some((a) => hasWordStart(t, a)) ||
      r.aliases.some((a) => !a.includes(' ') && a.length >= 5 && words.some((w) => distance(w, a) <= (a.length >= 8 ? 2 : 1))),
  );
}

/** Regles distinctes de tous les antecedents du dossier. */
export function conditionsOf(history: string[]): ConditionRule[] {
  const seen = new Map<string, ConditionRule>();
  for (const line of history) for (const r of recognizeConditions(line)) seen.set(r.id, r);
  return [...seen.values()];
}

/** Antecedents du dossier qui concernent un plat (miel et diabete, merguez et tension…). */
export function conditionRulesIn(foodName: string, history: string[]): ConditionRule[] {
  const food = normalizeText(foodName);
  return conditionsOf(history).filter((r) => r.meals?.foods.some((f) => hasWordStart(food, f)));
}

/** « Diabète : sucré » pour un plat concerne par un antecedent du dossier. */
export function conditionWarningsIn(foodName: string, history: string[]): string[] {
  return conditionRulesIn(foodName, history).map((r) => `${r.name} : ${r.meals!.why}`);
}

/** Effort maximum conseille d'apres les antecedents (le plus prudent), sinon null. */
export function conditionMaxIntensity(history: string[]): ConditionIntensity | null {
  const levels = conditionsOf(history).map((r) => r.activity?.maxIntensity).filter(Boolean);
  return levels.includes('LOW') ? 'LOW' : levels.includes('MODERATE') ? 'MODERATE' : null;
}

/** Explication montree pendant la saisie d'un antecedent. */
export function describeCondition(r: ConditionRule): string {
  const parts = [`Reconnu : ${r.kind}.`];
  if (r.meals) parts.push(`Dans vos repas, nous signalerons les plats à limiter (${r.meals.examples.join(', ')}).`);
  if (r.activity) {
    const effort = r.activity.maxIntensity === 'LOW' ? 'effort doux seulement. ' : r.activity.maxIntensity === 'MODERATE' ? 'effort modéré au maximum. ' : '';
    const advice = effort ? r.activity.advice : r.activity.advice[0].toLowerCase() + r.activity.advice.slice(1);
    parts.push(`Pour l’activité : ${effort}${advice}`);
  }
  return parts.join(' ');
}
