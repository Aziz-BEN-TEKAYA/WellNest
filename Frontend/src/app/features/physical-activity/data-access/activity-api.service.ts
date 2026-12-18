import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import {
  ActivityGoal,
  ActivityRestriction,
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
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/v1/activity`;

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
