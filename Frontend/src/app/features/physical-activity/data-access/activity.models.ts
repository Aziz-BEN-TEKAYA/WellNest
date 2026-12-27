/**
 * Modeles alignes sur les DTO du microservice Physical Activity (Backend/MS2, package dto).
 * Si un DTO Java change, mettre a jour ce fichier.
 */

export type IntensityLevel = 'LOW' | 'MODERATE' | 'HIGH';
export type DataSource = 'MANUAL' | 'SYNTHETIC' | 'DEVICE' | 'IMPORT';
export type GoalType = 'DAILY_STEPS' | 'WEEKLY_ACTIVE_MINUTES' | 'SESSIONS_PER_WEEK';
export type AlertType = 'STEP_DROP' | 'SEDENTARY_INCREASE' | 'ACTIVITY_DROP';
export type AlertStatus = 'NEW' | 'ACKNOWLEDGED' | 'DISMISSED';

export interface Category {
  id: number;
  name: string;
  description: string | null;
  icon: string | null;
  defaultIntensity: IntensityLevel | null;
  activityTypeCount: number;
}

export interface ActivityType {
  id: number;
  name: string;
  intensity: IntensityLevel;
  metValue: number;
  suitableForSeniors: boolean;
  description: string | null;
  categoryId: number;
  categoryName: string;
}

export interface ActivitySession {
  id: number;
  userId: string;
  activityTypeId: number;
  activityTypeName: string;
  categoryName: string;
  intensity: IntensityLevel;
  startTime: string;
  endTime: string | null;
  durationMinutes: number;
  distanceMeters: number;
  perceivedEffort: number;
  notes: string | null;
  source: DataSource;
  /** Avis du senior sur la seance (1 a 5), null tant qu'il n'en a pas donne. */
  feedbackRating?: number | null;
  feedbackComment?: string | null;
  feedbackRecommended?: boolean | null;
}

export interface SessionFeedbackRequest {
  rating: number;
  comment?: string | null;
  recommended?: boolean | null;
}

/** Bilan des seances d'une categorie sur une periode (requete d'agregation de MS2). */
export interface CategoryActivityStats {
  categoryId: number;
  categoryName: string;
  sessionCount: number;
  totalMinutes: number;
  totalDistanceMeters: number | null;
  averageEffort: number | null;
}

export interface RecommendedActivity {
  id: number;
  name: string;
  intensity: IntensityLevel;
  categoryId: number;
  categoryName: string;
  /** Moyenne des avis laisses sur les seances de ce type ; null s'il n'y en a pas. */
  averageRating: number | null;
  reviewCount: number;
}

/** Activites du jour calculees par MS2 : consignes, alertes, nuits difficiles (Kafka) et sante (Feign). */
export interface DailyRecommendation {
  userId: string;
  date: string;
  maxIntensity: IntensityLevel | null;
  healthStatus: string | null;
  reasons: string[];
  activities: RecommendedActivity[];
}

/** Corps de POST / PUT /categories (reserve a ADMIN). */
export interface CategoryRequest {
  name: string;
  description: string | null;
  icon: string | null;
  defaultIntensity: IntensityLevel | null;
}

/** Corps de POST / PUT /activity-types (reserve a ADMIN). */
export interface ActivityTypeRequest {
  name: string;
  intensity: IntensityLevel;
  metValue: number;
  suitableForSeniors: boolean;
  description: string | null;
  categoryId: number;
}

export interface SedentaryPeriodRequest {
  userId: string;
  startTime: string;
  endTime: string | null;
  durationMinutes: number | null;
}

export interface SedentaryPeriod {
  id: number;
  userId: string;
  startTime: string;
  endTime: string | null;
  durationMinutes: number;
}

export interface ActivitySessionRequest {
  userId: string;
  activityTypeId: number;
  startTime: string;
  endTime?: string | null;
  durationMinutes?: number | null;
  distanceMeters?: number | null;
  perceivedEffort?: number | null;
  notes?: string | null;
  source?: DataSource;
}

export interface DailySummary {
  id: number;
  userId: string;
  date: string;
  steps: number;
  distanceMeters: number;
  activeMinutes: number;
  sedentaryMinutes: number;
  source: DataSource;
}

export interface DailySummaryRequest {
  userId: string;
  date: string;
  steps: number;
  distanceMeters: number | null;
  activeMinutes: number | null;
  sedentaryMinutes: number | null;
  source: DataSource;
}

export interface ActivityGoal {
  id: number;
  userId: string;
  goalType: GoalType;
  targetValue: number;
  startDate: string;
  endDate: string | null;
  active: boolean;
}

export interface ActivityGoalRequest {
  userId: string;
  goalType: GoalType;
  targetValue: number;
  startDate: string;
  endDate: string | null;
  active: boolean;
}

export interface ActivityRestrictionRequest {
  userId: string;
  maxIntensity: IntensityLevel | null;
  origin: 'PERSONAL' | 'PROFESSIONAL';
  notes: string | null;
  excludedCategoryIds: number[];
}

export interface ActivityRestriction {
  id: number;
  userId: string;
  maxIntensity: IntensityLevel | null;
  origin: 'PERSONAL' | 'PROFESSIONAL';
  notes: string | null;
  excludedCategories: { id: number; name: string }[];
}

export interface MobilityAlert {
  id: number;
  userId: string;
  detectedOn: string;
  alertType: AlertType;
  baselineValue: number;
  observedValue: number;
  deviationPercent: number;
  status: AlertStatus;
}

/** Format d'erreur commun renvoye par MS2 (exception/ErrorResponse). */
export interface ApiError {
  status: number;
  message: string;
  fieldErrors?: Record<string, string>;
}
