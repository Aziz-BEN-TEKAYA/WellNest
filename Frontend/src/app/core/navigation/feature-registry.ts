import { Routes } from '@angular/router';
import { IconName } from '../../shared/ui/icon';
import { WellNestRole } from '../auth/auth.service';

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
  /** Reserve a ces roles (lien du menu masque et route protegee). Absent : pour tout le monde. */
  roles?: WellNestRole[];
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
    owner: 'MS3 Health Profile — Jihen Sliti',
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
    owner: 'MS1 Nutrition & Hydration — Fatma Boussaada',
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
    path: 'sorties',
    label: 'Sorties et activités',
    icon: 'calendar',
    owner: 'MS5 Caregiver & Social (hub d\'activités) — Hiba Ben Youssef',
    loadRoutes: () =>
      import('../../features/social-activities/social-activities.routes').then((m) => m.SOCIAL_ACTIVITIES_ROUTES),
  },
  {
    path: 'boutique',
    label: 'Boutique',
    icon: 'cart',
    owner: 'MS6 Equipment Store — Molka Jmal',
    loadRoutes: () => import('../../features/store/store.routes').then((m) => m.STORE_ROUTES),
  },
  {
    path: 'mon-rapport',
    label: 'Mon rapport',
    icon: 'file',
    owner: 'MS7 WellNest AI Engine — collectif',
    loadRoutes: () => import('../../features/daily-report/daily-report.routes').then((m) => m.DAILY_REPORT_ROUTES),
  },
  {
    path: 'administration',
    label: 'Administration',
    icon: 'shield',
    owner: 'Commun — administrateur de la plateforme',
    roles: ['ADMIN'],
    loadRoutes: () => import('../../features/admin/admin.routes').then((m) => m.ADMIN_ROUTES),
  },
];
