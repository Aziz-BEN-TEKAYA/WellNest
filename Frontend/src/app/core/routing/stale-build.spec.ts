import { NavigationError } from '@angular/router';
import { isStaleBuildError, reloadOnStaleBuild } from './stale-build';

describe('reloadOnStaleBuild', () => {
  const memory = () => {
    const values = new Map<string, string>();
    return { getItem: (k: string) => values.get(k) ?? null, setItem: (k: string, v: string) => void values.set(k, v) };
  };
  const staleError = new TypeError('Failed to fetch dynamically imported module: http://localhost:4200/chunk-ABC.js');

  it('reconnaît une page dont le fichier JS a disparu', () => {
    expect(isStaleBuildError(staleError)).toBe(true);
    expect(isStaleBuildError(new Error('Http failure response: 500'))).toBe(false);
  });

  it('recharge une seule fois la page demandée', () => {
    const storage = memory();
    const reloaded: string[] = [];
    const event = new NavigationError(1, '/sante', staleError);
    reloadOnStaleBuild(event, storage, (url) => reloaded.push(url));
    reloadOnStaleBuild(event, storage, (url) => reloaded.push(url));
    expect(reloaded).toEqual(['/sante']);
  });

  it('ne recharge pas pour une autre erreur', () => {
    const reloaded: string[] = [];
    reloadOnStaleBuild(new NavigationError(1, '/sante', new Error('guard')), memory(), (url) => reloaded.push(url));
    expect(reloaded).toEqual([]);
  });
});
