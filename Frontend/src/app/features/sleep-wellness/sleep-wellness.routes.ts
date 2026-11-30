import { Routes } from '@angular/router';

export const SLEEP_WELLNESS_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/sleep-wellness-page').then((m) => m.SleepWellnessPage) },
];
