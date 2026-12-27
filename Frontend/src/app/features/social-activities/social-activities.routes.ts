import { Routes } from '@angular/router';

export const SOCIAL_ACTIVITIES_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/social-activities-page').then((m) => m.SocialActivitiesPage) },
];
