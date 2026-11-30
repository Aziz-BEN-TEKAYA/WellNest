import { Routes } from '@angular/router';

export const NUTRITION_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/nutrition-page').then((m) => m.NutritionPage) },
];
