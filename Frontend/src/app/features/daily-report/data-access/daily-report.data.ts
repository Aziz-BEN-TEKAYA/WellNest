import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of, throwError } from 'rxjs';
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

export interface CurvePoint {
  date: string;
  value: number | null;
  display: string | null;
}

/** GET /users/{id}/history : une courbe par habitude (28 jours, reference, prevision a 7 jours). */
export interface HabitCurve {
  metric: string;
  label: string;
  domain: string;
  better: 'up' | 'down' | null;
  points: CurvePoint[];
  baseline: number | null;
  baselineDisplay: string | null;
  forecast: CurvePoint[];
  trend: 'UP' | 'STABLE' | 'DOWN' | null;
}

/** GET /users/{id}/anomalies : journees inhabituelles (Isolation Forest). */
export interface UnusualDay {
  date: string;
  score: number;
  isAnomaly: boolean;
  signals: string[];
  explanation: string;
}

export interface PeerComparison {
  metric: string;
  label: string;
  mine: number;
  group: number;
  mineDisplay: string;
  groupDisplay: string;
}

/** GET /users/{id}/cluster : profil K-Means et comparaison au groupe. */
export interface BehaviourProfile {
  clusterId: number | null;
  label: string;
  peerCount: number;
  peers: PeerComparison[];
}

export interface Insights {
  curves: HabitCurve[];
  unusualDays: UnusualDay[];
  profile: BehaviourProfile | null;
}

/** Ordre d'affichage des courbes : les habitudes les plus parlantes d'abord. */
const CURVE_ORDER = ['daily_steps', 'sleep_minutes', 'daily_water_ml', 'social_interactions', 'mood_score',
  'daily_active_minutes', 'daily_sedentary_minutes', 'stress_level', 'daily_calories', 'WEIGHT', 'BLOOD_PRESSURE', 'GLYCEMIA'];

/** Rapport du jour et analyses de l'utilisateur affiche, calcules par l'AI Engine (MS7). */
@Injectable({ providedIn: 'root' })
export class DailyReportDataService {
  private readonly http = inject(HttpClient);
  private readonly user = inject(CurrentUserService);
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/v1/ai`;

  private url(path: string): string {
    return `${this.baseUrl}/users/${encodeURIComponent(this.user.userId())}/${path}`;
  }

  /** null : MS7 repond, mais il n'a pas encore de rapport pour aujourd'hui (404). */
  load(): Observable<DailyReport | null> {
    return this.http.get<DailyReport>(this.url('daily-report')).pipe(
      catchError((error: unknown) =>
        error instanceof HttpErrorResponse && error.status === 404 ? of(null) : throwError(() => error),
      ),
    );
  }

  /** Courbes (seulement celles qui ont une reference d'habitudes), journees inhabituelles des 28 derniers jours et profil. Une partie absente n'empeche pas le reste. */
  insights(today = new Date()): Observable<Insights> {
    const from = isoDate(new Date(today.getFullYear(), today.getMonth(), today.getDate() - 28));
    return forkJoin({
      curves: this.http.get<HabitCurve[]>(this.url('history')).pipe(catchError(() => of([]))),
      unusualDays: this.http
        .get<UnusualDay[]>(this.url('anomalies'), { params: { from, onlyAnomalies: true } })
        .pipe(catchError(() => of([]))),
      profile: this.http.get<BehaviourProfile>(this.url('cluster')).pipe(catchError(() => of(null))),
    }).pipe(map((i) => ({ ...i, curves: sortCurves(i.curves.filter((c) => c.baseline !== null)) })));
  }
}

export function sortCurves(curves: HabitCurve[]): HabitCurve[] {
  const rank = (m: string) => (CURVE_ORDER.indexOf(m) + 1 || 99);
  return [...curves].sort((a, b) => rank(a.metric) - rank(b.metric));
}

/** Les 28 derniers jours (jusqu'a hier), en 4 semaines, avec les journees inhabituelles marquees. */
export interface CalendarDay {
  date: string;
  day: number;
  weekday: string;
  unusual: UnusualDay | null;
}

export function calendar(unusual: UnusualDay[], today: Date): CalendarDay[] {
  const byDate = new Map(unusual.filter((u) => u.isAnomaly).map((u) => [u.date, u]));
  return Array.from({ length: 28 }, (_, i) => {
    const d = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 28 + i);
    const date = isoDate(d);
    return {
      date,
      day: d.getDate(),
      weekday: d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }),
      unusual: byDate.get(date) ?? null,
    };
  });
}

export function isoDate(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}
