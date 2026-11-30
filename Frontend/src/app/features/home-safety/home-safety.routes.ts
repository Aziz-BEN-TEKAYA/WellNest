import { Routes } from '@angular/router';

export const HOME_SAFETY_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/home-safety-page').then((m) => m.HomeSafetyPage) },
];
