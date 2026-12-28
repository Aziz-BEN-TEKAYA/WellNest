/**
 * « de » + nom, avec l'élision du français : « de Mongi », mais « d'Aicha », « d'Ines ».
 * Le h n'est pas élidé (« de Habib », « de Hela ») : la plupart des prénoms tunisiens en h sont aspirés.
 */
export function deName(name: string): string {
  const trimmed = name.trim();
  return /^[aeiouyàâäéèêëîïôöùûü]/i.test(trimmed) ? `d'${trimmed}` : `de ${trimmed}`;
}
