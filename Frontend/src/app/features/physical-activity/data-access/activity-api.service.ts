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

  private userParams(userId: string, from?: string, to?: string): HttpParams {
    let params = new HttpParams().set('userId', userId);
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return params;
  }
}
