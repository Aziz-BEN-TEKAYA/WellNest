import { Routes } from '@angular/router';

export const CAREGIVER_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/caregiver-page').then((m) => m.CaregiverPage) },
];
