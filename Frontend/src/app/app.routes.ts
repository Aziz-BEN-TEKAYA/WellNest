import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { AuthService } from './core/auth/auth.service';
import { roleGuard } from './core/auth/role.guard';
import { FEATURES } from './core/navigation/feature-registry';
import { Shell } from './core/layout/shell';

/**
 * Les routes sont construites a partir du registre : ajouter une fonctionnalite
 * se fait dans core/navigation/feature-registry.ts, pas ici.
 */
export const routes: Routes = [
  {
    path: 'emergency-pass/:token',
    title: 'Passeport d\'urgence — WellNest',
    loadComponent: () =>
      import('./features/health-profile/pages/emergency-pass-public/emergency-pass-public.page')
        .then((m) => m.EmergencyPassPublicPage),
  },
  {
    path: '',
    component: Shell,
    children: [
      ...FEATURES.map((feature) => ({
        path: feature.path,
        title: `${feature.label} — WellNest`,
        loadChildren: feature.loadRoutes,
        canActivate: feature.roles ? [roleGuard(...feature.roles)] : [],
      })),
      // L'administrateur arrive sur la liste des seniors tant qu'il n'en consulte aucun.
      {
        path: '',
        pathMatch: 'full',
        redirectTo: () => {
          const auth = inject(AuthService);
          return auth.hasRole('ADMIN') && !auth.readOnly() ? 'administration' : 'accueil';
        },
      },
    ],
  },
  { path: '**', redirectTo: 'accueil' },
];
