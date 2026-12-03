import { Routes } from '@angular/router';

export const DAILY_REPORT_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/daily-report-page').then((m) => m.DailyReportPage) },
];
