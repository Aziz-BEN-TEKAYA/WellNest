import { Routes } from '@angular/router';
import { FEATURES } from './core/navigation/feature-registry';
import { Shell } from './core/layout/shell';

/**
 * Les routes sont construites a partir du registre : ajouter une fonctionnalite
 * se fait dans core/navigation/feature-registry.ts, pas ici.
 */
export const routes: Routes = [
  {
    path: '',
    component: Shell,
    children: [
      ...FEATURES.map((feature) => ({
        path: feature.path,
        title: `${feature.label} — WellNest`,
        loadChildren: feature.loadRoutes,
      })),
      { path: '', pathMatch: 'full', redirectTo: 'accueil' },
    ],
  },
  { path: '**', redirectTo: 'accueil' },
];
