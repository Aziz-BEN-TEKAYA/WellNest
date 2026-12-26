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
