import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, of, throwError } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';

/** Reponse de l'AI Engine (MS7) : GET /api/v1/ai/users/{id}/daily-report. */
export interface DailyReport {
  userId: string;
  date: string;
  summary: string;
  goingWell: string[];
  toWatch: string[];
  ideas: string[];
  limitsNote: string;
  /** RULES : phrases modeles ; LOCAL_LLM : resume reformule par l'IA locale */
  generatedBy: 'RULES' | 'LOCAL_LLM';
  /** true si au moins une partie des donnees analysees est simulee */
  simulated: boolean;
}

/** Rapport du jour de l'utilisateur connecte, redige par l'AI Engine (MS7). */
@Injectable({ providedIn: 'root' })
export class DailyReportDataService {
  private readonly http = inject(HttpClient);
  private readonly user = inject(CurrentUserService);
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/v1/ai`;

  /** null : MS7 repond, mais il n'a pas encore de rapport pour aujourd'hui (404). */
  load(): Observable<DailyReport | null> {
    return this.http
      .get<DailyReport>(`${this.baseUrl}/users/${encodeURIComponent(this.user.userId())}/daily-report`)
      .pipe(
        catchError((error: unknown) =>
          error instanceof HttpErrorResponse && error.status === 404 ? of(null) : throwError(() => error),
        ),
      );
  }
}
