import { Routes } from '@angular/router';
import { IconName } from '../../shared/ui/icon';

/**
 * REGISTRE DES FONCTIONNALITES — le seul fichier partage entre toutes les equipes.
 *
 * Chaque microservice a UNE entree ici (lien du menu + chargement a la demande).
 * Tout le reste vit dans son dossier src/app/features/<dossier>/ : chacun peut modifier
 * ses pages, composants et services sans toucher au code des autres.
 */
export interface FeatureEntry {
  /** Segment d'URL, ex. 'activite' => http://localhost:4200/activite */
  path: string;
  /** Libelle du menu */
  label: string;
  icon: IconName;
  /** Microservice et responsable (documentation) */
  owner: string;
  loadRoutes: () => Promise<Routes>;
}

export const FEATURES: FeatureEntry[] = [
  {
    path: 'accueil',
    label: 'Accueil',
    icon: 'home',
    owner: 'Commun',
    loadRoutes: () => import('../../features/home/home.routes').then((m) => m.HOME_ROUTES),
  },
  {
    path: 'sante',
    label: 'Ma santé',
    icon: 'heart',
    owner: 'MS1 Health Profile — Fatma Boussaada',
    loadRoutes: () =>
      import('../../features/health-profile/health-profile.routes').then((m) => m.HEALTH_PROFILE_ROUTES),
  },
  {
    path: 'activite',
    label: 'Activité',
    icon: 'walk',
    owner: 'MS2 Physical Activity — Aziz Ben Tekaya',
    loadRoutes: () =>
      import('../../features/physical-activity/physical-activity.routes').then((m) => m.PHYSICAL_ACTIVITY_ROUTES),
  },
  {
    path: 'repas-et-eau',
    label: 'Repas et eau',
    icon: 'droplet',
    owner: 'MS3 Nutrition & Hydration — Jihen Sliti',
    loadRoutes: () => import('../../features/nutrition/nutrition.routes').then((m) => m.NUTRITION_ROUTES),
  },
  {
    path: 'sommeil-et-humeur',
    label: 'Sommeil et humeur',
    icon: 'moon',
    owner: 'MS4 Sleep & Mental Wellness — Mohamed Aziz Garwachi',
    loadRoutes: () =>
      import('../../features/sleep-wellness/sleep-wellness.routes').then((m) => m.SLEEP_WELLNESS_ROUTES),
  },
  {
    path: 'mes-proches',
    label: 'Mes proches',
    icon: 'users',
    owner: 'MS5 Caregiver & Social — Hiba Ben Youssef',
    loadRoutes: () => import('../../features/caregiver/caregiver.routes').then((m) => m.CAREGIVER_ROUTES),
  },
  {
    path: 'ma-maison',
    label: 'Ma maison',
    icon: 'shield',
    owner: 'MS6 — Molka Jmal (sujet en cours de validation)',
    loadRoutes: () => import('../../features/home-safety/home-safety.routes').then((m) => m.HOME_SAFETY_ROUTES),
  },
  {
    path: 'mon-rapport',
    label: 'Mon rapport',
    icon: 'file',
    owner: 'MS7 WellNest AI Engine — collectif',
    loadRoutes: () => import('../../features/daily-report/daily-report.routes').then((m) => m.DAILY_REPORT_ROUTES),
  },
];
