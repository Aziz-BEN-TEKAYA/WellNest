/** Outils de dates partages (format francais, jours relatifs). */

const WEEKDAY_SHORT = new Intl.DateTimeFormat('fr-FR', { weekday: 'short' });
const WEEKDAY_LONG = new Intl.DateTimeFormat('fr-FR', { weekday: 'long' });
const FULL = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' });

/** Date locale au format ISO (AAAA-MM-JJ), sans decalage de fuseau. */
export function toIsoDate(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function addDays(date: Date, days: number): Date {
  const copy = new Date(date);
  copy.setDate(copy.getDate() + days);
  return copy;
}

/** « 2026-11-10 » -> objet Date local (minuit). */
export function parseIsoDate(iso: string): Date {
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
  return new Date(y, m - 1, d);
}

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** « Mer. » */
export function shortWeekday(date: Date): string {
  return capitalize(WEEKDAY_SHORT.format(date));
}

/** « mardi 10 novembre » */
export function fullDate(date: Date): string {
  return FULL.format(date);
}

/** « Aujourd'hui », « Hier », « Lundi » (cette semaine) ou « 2 novembre ». */
export function relativeDay(date: Date, today = new Date()): string {
  const diff = Math.round((parseIsoDate(toIsoDate(today)).getTime() - parseIsoDate(toIsoDate(date)).getTime()) / 86_400_000);
  if (diff === 0) return "Aujourd'hui";
  if (diff === 1) return 'Hier';
  if (diff > 1 && diff < 7) return capitalize(WEEKDAY_LONG.format(date));
  return new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'long' }).format(date);
}

/** 320 -> « 5 h 20 », 45 -> « 45 min » */
export function formatMinutes(total: number): string {
  if (total < 60) return `${total} min`;
  const h = Math.floor(total / 60);
  const m = total % 60;
  return m ? `${h} h ${String(m).padStart(2, '0')}` : `${h} h`;
}
