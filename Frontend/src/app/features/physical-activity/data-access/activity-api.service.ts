import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import {
  ActivityGoal,
  ActivityGoalRequest,
  ActivityRestriction,
  ActivityRestrictionRequest,
  ActivitySession,
  ActivitySessionRequest,
  ActivityType,
  ActivityTypeRequest,
  CategoryActivityStats,
  CategoryRequest,
  SedentaryPeriodRequest,
  DailyRecommendation,
  SedentaryPeriod,
  SessionFeedbackRequest,
  AlertStatus,
  Category,
  DailySummary,
  DailySummaryRequest,
  MobilityAlert,
} from './activity.models';

/**
 * Acces HTTP au microservice Physical Activity (base /api/v1/activity).
 * Une methode par endpoint, sans logique : la mise en forme est faite par la facade.
 */
@Injectable({ providedIn: 'root' })
export class ActivityApiService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(APP_CONFIG).apiBaseUrl;
  private readonly baseUrl = `${this.apiBaseUrl}/api/v1/activity`;

  /** Antecedents du dossier sante (Health Profile), un par ligne, pour adapter les idees d'activites. */
  healthHistory(userId: string): Observable<string[]> {
    return this.http
      .get<{ antecedents: string | null }>(`${this.apiBaseUrl}/api/health/profiles/user/${userId}`)
      .pipe(map((p) => (p.antecedents ?? '').split('\n').map((x) => x.trim()).filter(Boolean)));
  }

  categories(): Observable<Category[]> {
    return this.http.get<Category[]>(`${this.baseUrl}/categories`);
  }

  activityTypesOfCategory(categoryId: number): Observable<ActivityType[]> {
    return this.http.get<ActivityType[]>(`${this.baseUrl}/categories/${categoryId}/activity-types`);
  }

  /** Tous les types d'activite (administration du referentiel). */
  allActivityTypes(): Observable<ActivityType[]> {
    return this.http.get<ActivityType[]>(`${this.baseUrl}/activity-types`);
  }

  // ---------- Referentiel (ADMIN)
  saveCategory(request: CategoryRequest, id?: number): Observable<Category> {
    return id
      ? this.http.put<Category>(`${this.baseUrl}/categories/${id}`, request)
      : this.http.post<Category>(`${this.baseUrl}/categories`, request);
  }

  deleteCategory(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/categories/${id}`);
  }

  saveActivityType(request: ActivityTypeRequest, id?: number): Observable<ActivityType> {
    return id
      ? this.http.put<ActivityType>(`${this.baseUrl}/activity-types/${id}`, request)
      : this.http.post<ActivityType>(`${this.baseUrl}/activity-types`, request);
  }

  deleteActivityType(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/activity-types/${id}`);
  }

  suitableActivityTypes(): Observable<ActivityType[]> {
    return this.http.get<ActivityType[]>(`${this.baseUrl}/activity-types`, {
      params: { suitableForSeniors: true },
    });
  }

  sessions(userId: string, from?: string, to?: string): Observable<ActivitySession[]> {
    return this.http.get<ActivitySession[]>(`${this.baseUrl}/sessions`, { params: this.userParams(userId, from, to) });
  }

  createSession(request: ActivitySessionRequest): Observable<ActivitySession> {
    return this.http.post<ActivitySession>(`${this.baseUrl}/sessions`, request);
  }

  session(id: number): Observable<ActivitySession> {
    return this.http.get<ActivitySession>(`${this.baseUrl}/sessions/${id}`);
  }

  updateSession(id: number, request: ActivitySessionRequest): Observable<ActivitySession> {
    return this.http.put<ActivitySession>(`${this.baseUrl}/sessions/${id}`, request);
  }

  deleteSession(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/sessions/${id}`);
  }

  /** Avis sur une seance : MS2 publie l'evenement Kafka wellnest.activity.session-reviewed. */
  giveFeedback(id: number, request: SessionFeedbackRequest): Observable<ActivitySession> {
    return this.http.put<ActivitySession>(`${this.baseUrl}/sessions/${id}/feedback`, request);
  }

  statsByCategory(userId: string, from?: string, to?: string): Observable<CategoryActivityStats[]> {
    return this.http.get<CategoryActivityStats[]>(`${this.baseUrl}/sessions/stats/by-category`, {
      params: this.userParams(userId, from, to),
    });
  }

  dailyRecommendation(userId: string): Observable<DailyRecommendation> {
    return this.http.get<DailyRecommendation>(`${this.baseUrl}/recommendations/daily`, { params: { userId } });
  }

  sedentaryPeriods(userId: string, from?: string, to?: string): Observable<SedentaryPeriod[]> {
    return this.http.get<SedentaryPeriod[]>(`${this.baseUrl}/sedentary-periods`, { params: this.userParams(userId, from, to) });
  }

  saveSedentaryPeriod(request: SedentaryPeriodRequest, id?: number): Observable<SedentaryPeriod> {
    return id
      ? this.http.put<SedentaryPeriod>(`${this.baseUrl}/sedentary-periods/${id}`, request)
      : this.http.post<SedentaryPeriod>(`${this.baseUrl}/sedentary-periods`, request);
  }

  deleteSedentaryPeriod(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/sedentary-periods/${id}`);
  }

  dailySummaries(userId: string, from?: string, to?: string): Observable<DailySummary[]> {
    return this.http.get<DailySummary[]>(`${this.baseUrl}/daily`, { params: this.userParams(userId, from, to) });
  }

  createDailySummary(request: DailySummaryRequest): Observable<DailySummary> {
    return this.http.post<DailySummary>(`${this.baseUrl}/daily`, request);
  }

  updateDailySummary(id: number, request: DailySummaryRequest): Observable<DailySummary> {
    return this.http.put<DailySummary>(`${this.baseUrl}/daily/${id}`, request);
  }

  activeGoals(userId: string): Observable<ActivityGoal[]> {
    return this.http.get<ActivityGoal[]>(`${this.baseUrl}/goals`, { params: { userId, activeOnly: true } });
  }

  /** Cree l'objectif, ou le modifie s'il existe deja. */
  saveGoal(request: ActivityGoalRequest, id?: number): Observable<ActivityGoal> {
    return id
      ? this.http.put<ActivityGoal>(`${this.baseUrl}/goals/${id}`, request)
      : this.http.post<ActivityGoal>(`${this.baseUrl}/goals`, request);
  }

  deleteGoal(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/goals/${id}`);
  }

  createRestriction(request: ActivityRestrictionRequest): Observable<ActivityRestriction> {
    return this.http.post<ActivityRestriction>(`${this.baseUrl}/restrictions`, request);
  }

  /** Ajoute ou retire une categorie a eviter sur une consigne existante. */
  excludeCategory(restrictionId: number, categoryId: number, exclude: boolean): Observable<ActivityRestriction> {
    const url = `${this.baseUrl}/restrictions/${restrictionId}/excluded-categories/${categoryId}`;
    return exclude ? this.http.put<ActivityRestriction>(url, null) : this.http.delete<ActivityRestriction>(url);
  }

  deleteRestriction(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/restrictions/${id}`);
  }

  restrictions(userId: string): Observable<ActivityRestriction[]> {
    return this.http.get<ActivityRestriction[]>(`${this.baseUrl}/restrictions`, { params: { userId } });
  }

  alerts(userId: string, status?: AlertStatus): Observable<MobilityAlert[]> {
    let params = new HttpParams().set('userId', userId);
    if (status) params = params.set('status', status);
    return this.http.get<MobilityAlert[]>(`${this.baseUrl}/alerts`, { params });
  }

  /** ACKNOWLEDGED : « c'est note » ; DISMISSED : alerte ecartee. Elle disparait alors du tableau de bord. */
  changeAlertStatus(id: number, status: Exclude<AlertStatus, 'NEW'>): Observable<MobilityAlert> {
    return this.http.patch<MobilityAlert>(`${this.baseUrl}/alerts/${id}/status`, { status });
  }

  private userParams(userId: string, from?: string, to?: string): HttpParams {
    let params = new HttpParams().set('userId', userId);
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return params;
  }
}
