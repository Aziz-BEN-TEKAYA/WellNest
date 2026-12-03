import { Routes } from '@angular/router';

export const HEALTH_PROFILE_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/health-profile-page').then((m) => m.HealthProfilePage) },
];
