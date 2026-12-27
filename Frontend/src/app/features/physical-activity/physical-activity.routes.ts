import { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/role.guard';

/** Routes de la fonctionnalite Activite (MS2 Physical Activity), chargees a la demande. */
export const PHYSICAL_ACTIVITY_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/activity-page/activity-page').then((m) => m.ActivityPage) },
  {
    path: 'ajouter',
    title: 'Ajouter une activité — WellNest',
    loadComponent: () => import('./pages/add-activity-page/add-activity-page').then((m) => m.AddActivityPage),
  },
  {
    path: 'mes-pas',
    title: 'Mes pas du jour — WellNest',
    loadComponent: () => import('./pages/daily-steps-page/daily-steps-page').then((m) => m.DailyStepsPage),
  },
  {
    path: 'referentiel',
    title: 'Référentiel des activités — WellNest',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () => import('./pages/referential-page/referential-page').then((m) => m.ReferentialPage),
  },
];
