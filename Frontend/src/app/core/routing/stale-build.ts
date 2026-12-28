import { NavigationError } from '@angular/router';

/**
 * Après une reconstruction du front, les fichiers JS des pages changent de nom. Un onglet resté ouvert
 * demande encore les anciens : la page ne s'ouvre pas et rien ne se passe au clic.
 * On recharge alors une seule fois l'adresse demandée, pour récupérer la nouvelle version.
 */
const RELOAD_KEY = 'wn-stale-build-reload';

export function isStaleBuildError(error: unknown): boolean {
  const message = error instanceof Error ? error.message : String(error ?? '');
  return /dynamically imported module|Importing a module script failed|error loading dynamically imported module|ChunkLoadError|Loading chunk/i.test(message);
}

/** Pour withNavigationErrorHandler : recharge la page demandée, sans boucle si l'erreur revient. */
export function reloadOnStaleBuild(
  event: NavigationError,
  storage: Pick<Storage, 'getItem' | 'setItem'> = sessionStorage,
  reload: (url: string) => void = (url) => location.assign(url),
): void {
  if (!isStaleBuildError(event.error) || storage.getItem(RELOAD_KEY) === event.url) return;
  storage.setItem(RELOAD_KEY, event.url);
  reload(event.url);
}
