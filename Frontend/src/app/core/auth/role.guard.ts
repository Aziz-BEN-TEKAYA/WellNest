import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService, WellNestRole } from './auth.service';

/**
 * Reserve une route a certains roles. Exemple dans un fichier *.routes.ts :
 *   { path: 'admin', canActivate: [roleGuard('ADMIN')], loadComponent: ... }
 * Sans le role : retour a l'accueil. En mode demonstration, l'utilisateur a le role RETIREE.
 * (Ce n'est que du confort d'affichage : la vraie verification est faite par la Gateway et les microservices.)
 */
export function roleGuard(...roles: WellNestRole[]): CanActivateFn {
  return () => inject(AuthService).hasRole(...roles) || inject(Router).parseUrl('/accueil');
}
