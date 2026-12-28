import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of, switchMap, throwError } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { IconName, Tone } from '../../../shared/ui';

export interface Measure {
  icon: IconName;
  tone: Tone;
  title: string;
  value: string;
  caption: string;
  status: 'ok' | 'warn';
  statusLabel: string;
}

export interface DayReading {
  day: string;
  value: string;
}

export interface Appointment {
  id: number;
  /** Valeurs brutes, pour pre-remplir la modification. */
  date: string;
  time: string;
  doctor: string;
  reason: string;
  day: number;
  month: string;
  title: string;
  details: string;
  reminder: string;
}

export interface AccessEntry {
  who: string;
  what: string;
  when: string;
  granted: boolean;
}

/** Element du dossier (traitement ou allergie) avec son identifiant MS3. */
export interface RecordItem {
  id: number;
  label: string;
  /** Champs bruts d'un traitement (pour le modifier). */
  name?: string;
  dosage?: string;
  start?: string | null;
  end?: string | null;
}

/** Une mesure de l'historique, avec son identifiant MS3 (pour la supprimer). */
export interface RecentMeasure {
  id: number;
  title: string;
  value: string;
  when: string;
  toWatch: boolean;
}

export interface HealthProfile {
  profileId: number;
  userId: string;
  measures: Measure[];
  alert: { title: string; text: string } | null;
  bloodPressureWeek: DayReading[];
  appointments: Appointment[];
  recentMeasures: RecentMeasure[];
  record: { treatments: RecordItem[]; allergies: RecordItem[]; history: string[] };
}

export type MeasurementType = 'BLOOD_PRESSURE' | 'WEIGHT' | 'GLYCEMIA';

/** Evolution d'une mesure sur la periode (GET /measurements/trends). */
export interface Trend {
  type: MeasurementType;
  title: string;
  average: string;
  /** « en hausse de 4 % », « en baisse de 2 % » ou « stable ». */
  change: string;
  direction: 'up' | 'down' | 'stable';
  period: string;
}

/** Alerte enregistree par MS3 quand une mesure sort des valeurs habituelles (GET /alerts). */
export interface HealthAlert {
  id: number;
  message: string;
  when: string;
}

export type WeatherCode = 'FOG' | 'SUNNY' | 'CLOUDY' | 'WATCH';

/** « Meteo de sante » des 7 derniers jours (GET /profiles/{id}/weather). */
export interface HealthWeather {
  weatherCode: WeatherCode;
  title: string;
  message: string;
  watchedCount: number;
  periodDays: number;
  nextAppointmentTitle: string | null;
  daysUntilAppointment: number | null;
}

export interface HealthInsights {
  trends: Trend[];
  alerts: HealthAlert[];
}

interface ApiTrend {
  type: MeasurementType;
  averageValue: number | null;
  variation: number | null;
  period: string;
}

/** Reponses de MS3 (/api/health). */
interface ApiMeasurement {
  id: number;
  type: MeasurementType;
  value: number;
  unit: string | null;
  timestamp: string;
  status: 'STABLE' | 'TO_WATCH';
  alerts: { id: number; message: string; detectedAt: string }[];
}

interface ApiProfile {
  id: number;
  userId: string;
  antecedents: string | null;
  allergies: { id: number; name: string }[];
  treatments: { id: number; name: string; dosage: string | null; startDate?: string | null; endDate?: string | null }[];
  appointments: { id: number; dateTime: string; doctorName: string | null; reason: string | null; reminderSent: boolean }[];
  measurements: ApiMeasurement[];
}

interface ApiAccess {
  actorRoles: string;
  resource: string;
  granted: boolean;
  accessedAt: string;
}

export const MEASURE_LABELS: Record<MeasurementType, { title: string; unit: string; icon: IconName; tone: Tone }> = {
  BLOOD_PRESSURE: { title: 'Tension', unit: 'cmHg', icon: 'heart', tone: 'health' },
  WEIGHT: { title: 'Poids', unit: 'kg', icon: 'walk', tone: 'calendar' },
  GLYCEMIA: { title: 'Glycémie à jeun', unit: 'g/L', icon: 'droplet', tone: 'star' },
};

const ROLE_LABELS: Record<string, string> = {
  CAREGIVER: 'Votre aidant',
  SPECIALIST: 'Un professionnel de santé',
  ADMIN: "L'administrateur",
  AI_ENGINE: 'Le service de conseils',
  RETIREE: 'Une autre personne',
};

/** Donnees « Ma sante » servies par MS3 Health Profile (/api/health). */
@Injectable({ providedIn: 'root' })
export class HealthProfileDataService {
  private readonly http = inject(HttpClient);
  private readonly user = inject(CurrentUserService);
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/health`;

  /** Profil du senior ; cree un dossier vide la premiere fois (404). */
  load(): Observable<HealthProfile> {
    const userId = this.user.userId();
    return this.http.get<ApiProfile>(`${this.baseUrl}/profiles/user/${userId}`).pipe(
      catchError((e: HttpErrorResponse) =>
        e.status === 404 ? this.http.post<ApiProfile>(`${this.baseUrl}/profiles`, { userId }) : throwError(() => e),
      ),
      map((p) => toHealthProfile(p, new Date())),
    );
  }

  addMeasurement(profileId: number, type: MeasurementType, value: number): Observable<unknown> {
    return this.http.post(
      `${this.baseUrl}/measurements`,
      { type, value, unit: MEASURE_LABELS[type].unit, timestamp: localIso(new Date()), source: 'MANUAL' },
      { params: { profileId } },
    );
  }

  addAppointment(profileId: number, dateTime: string, doctorName: string, reason: string): Observable<unknown> {
    return this.http.post(`${this.baseUrl}/appointments`, { dateTime, doctorName, reason }, { params: { profileId } });
  }

  updateAppointment(id: number, dateTime: string, doctorName: string, reason: string): Observable<unknown> {
    return this.http.put(`${this.baseUrl}/appointments/${id}`, { dateTime, doctorName, reason: reason || null });
  }

  deleteMeasurement(id: number): Observable<unknown> {
    return this.http.delete(`${this.baseUrl}/measurements/${id}`);
  }

  updateAllergy(id: number, name: string): Observable<unknown> {
    return this.http.put(`${this.baseUrl}/allergies/${id}`, { name });
  }

  updateTreatment(id: number, name: string, dosage: string, startDate: string | null, endDate: string | null): Observable<unknown> {
    return this.http.put(`${this.baseUrl}/treatments/${id}`, { name, dosage: dosage || null, startDate, endDate });
  }

  deleteAppointment(id: number): Observable<unknown> {
    return this.http.delete(`${this.baseUrl}/appointments/${id}`);
  }

  addAllergy(profileId: number, name: string): Observable<unknown> {
    return this.http.post(`${this.baseUrl}/allergies`, { name }, { params: { profileId } });
  }

  deleteAllergy(id: number): Observable<unknown> {
    return this.http.delete(`${this.baseUrl}/allergies/${id}`);
  }

  /** Dates au format AAAA-MM-JJ (LocalDate cote Java), ou null. */
  addTreatment(profileId: number, name: string, dosage: string, startDate: string | null, endDate: string | null): Observable<unknown> {
    return this.http.post(
      `${this.baseUrl}/treatments`,
      { name, dosage: dosage || null, startDate, endDate },
      { params: { profileId } },
    );
  }

  deleteTreatment(id: number): Observable<unknown> {
    return this.http.delete(`${this.baseUrl}/treatments/${id}`);
  }

  /** Les antecedents sont un texte du profil, un antecedent par ligne (PUT du profil complet). */
  saveHistory(p: HealthProfile, history: string[]): Observable<unknown> {
    return this.http.put(`${this.baseUrl}/profiles/${p.profileId}`, { userId: p.userId, antecedents: history.join('\n') || null });
  }

  /** Tendances sur 30 jours et alertes du dossier ; une partie indisponible n'empeche pas l'affichage du reste. */
  /** Meteo de sante ; null si MS3 ne repond pas (le reste de la page s'affiche quand meme). */
  weather(profileId: number): Observable<HealthWeather | null> {
    return this.http.get<HealthWeather>(`${this.baseUrl}/profiles/${profileId}/weather`).pipe(catchError(() => of(null)));
  }

  insights(profileId: number, days = 30): Observable<HealthInsights> {
    const params = { profileId };
    return forkJoin({
      trends: this.http
        .get<ApiTrend[]>(`${this.baseUrl}/measurements/trends`, { params: { ...params, days } })
        .pipe(catchError(() => of([] as ApiTrend[]))),
      alerts: this.http
        .get<{ id: number; message: string; detectedAt: string }[]>(`${this.baseUrl}/alerts`, { params })
        .pipe(catchError(() => of([]))),
    }).pipe(map(({ trends, alerts }) => toInsights(trends, alerts)));
  }

  /** « Qui a consulte mon dossier » : reserve au senior lui-meme (vide pour un aidant). */
  accessLog(): Observable<AccessEntry[]> {
    if (this.user.viewsFollowedSenior()) {
      return of([]);
    }
    return this.http.get<ApiAccess[]>(`${this.baseUrl}/profiles/user/${this.user.userId()}/access-log`).pipe(
      map((list) =>
        list.map((a) => ({
          who: ROLE_LABELS[a.actorRoles.split(',').find((r) => ROLE_LABELS[r]) ?? ''] ?? 'Une autre personne',
          what: a.resource,
          when: dayTime(new Date(a.accessedAt)),
          granted: a.granted,
        })),
      ),
      catchError(() => of([])),
    );
  }
}

/** Conversion de la reponse MS3 vers ce qu'affiche la page (exportee pour les tests). */
export function toHealthProfile(p: ApiProfile, now: Date): HealthProfile {
  const sorted = [...p.measurements].sort((a, b) => b.timestamp.localeCompare(a.timestamp));
  const latest = (t: MeasurementType) => sorted.find((m) => m.type === t);

  const measures: Measure[] = (Object.keys(MEASURE_LABELS) as MeasurementType[]).map((t) => {
    const m = latest(t);
    const l = MEASURE_LABELS[t];
    return {
      icon: l.icon,
      tone: l.tone,
      title: l.title,
      value: m ? `${number(m.value)} ${m.unit ?? l.unit}` : '—',
      caption: m ? when(new Date(m.timestamp), now) : 'Pas encore de mesure',
      status: m?.status === 'TO_WATCH' ? 'warn' : 'ok',
      statusLabel: m ? (m.status === 'TO_WATCH' ? 'À surveiller' : 'Stable') : 'À mesurer',
    };
  });

  const weekAgo = new Date(now.getTime() - 7 * 86_400_000);
  const watched = sorted.find((m) => m.status === 'TO_WATCH' && new Date(m.timestamp) >= weekAgo);
  const alert = watched
    ? {
        title: `${MEASURE_LABELS[watched.type].title} : valeur inhabituelle`,
        text:
          `${number(watched.value)} ${watched.unit ?? MEASURE_LABELS[watched.type].unit}, ${when(new Date(watched.timestamp), now).toLowerCase()}. ` +
          'Si cela se répète plusieurs jours, parlez-en à votre médecin. WellNest ne pose pas de diagnostic.',
      }
    : null;

  const bloodPressureWeek = sorted
    .filter((m) => m.type === 'BLOOD_PRESSURE')
    .slice(0, 7)
    .reverse()
    .map((m) => {
      const d = new Date(m.timestamp);
      return { day: sameDay(d, now) ? "Aujourd'hui" : weekday(d), value: number(m.value) };
    });

  const appointments = p.appointments
    .filter((a) => new Date(a.dateTime) >= startOfDay(now))
    .sort((a, b) => a.dateTime.localeCompare(b.dateTime))
    .map((a) => {
      const d = new Date(a.dateTime);
      return {
        id: a.id,
        date: a.dateTime.slice(0, 10),
        time: a.dateTime.slice(11, 16),
        doctor: a.doctorName ?? '',
        reason: a.reason ?? '',
        day: d.getDate(),
        month: d.toLocaleDateString('fr-FR', { month: 'short' }),
        title: a.doctorName || 'Rendez-vous',
        details: [capitalize(dayTime(d)), a.reason].filter(Boolean).join(', '),
        reminder: a.reminderSent ? 'Rappel envoyé' : 'Rappel la veille',
      };
    });

  return {
    profileId: p.id,
    userId: p.userId,
    measures,
    alert,
    bloodPressureWeek,
    appointments,
    recentMeasures: sorted.slice(0, 10).map((m) => ({
      id: m.id,
      title: MEASURE_LABELS[m.type]?.title ?? m.type,
      value: `${number(m.value)} ${m.unit ?? MEASURE_LABELS[m.type]?.unit ?? ''}`.trim(),
      when: capitalize(dayTime(new Date(m.timestamp))),
      toWatch: m.status === 'TO_WATCH',
    })),
    record: {
      treatments: p.treatments.map((t) => ({
        id: t.id,
        label: t.dosage ? `${t.name}, ${t.dosage}` : t.name,
        name: t.name,
        dosage: t.dosage ?? '',
        start: t.startDate ?? null,
        end: t.endDate ?? null,
      })),
      allergies: p.allergies.map((a) => ({ id: a.id, label: a.name })),
      history: (p.antecedents ?? '').split('\n').map((x) => x.trim()).filter(Boolean),
    },
  };
}

function number(v: number): string {
  return v.toLocaleString('fr-FR', { maximumFractionDigits: 2 });
}

function startOfDay(d: Date): Date {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate());
}

function sameDay(a: Date, b: Date): boolean {
  return startOfDay(a).getTime() === startOfDay(b).getTime();
}

function weekday(d: Date): string {
  return capitalize(d.toLocaleDateString('fr-FR', { weekday: 'short' }));
}

function hour(d: Date): string {
  return `${d.getHours()} h${d.getMinutes() ? ' ' + String(d.getMinutes()).padStart(2, '0') : ''}`;
}

/** « Ce matin à 8 h », « Hier à 7 h 45 », « Lundi 21 décembre ». */
function when(d: Date, now: Date): string {
  if (sameDay(d, now)) return `Aujourd'hui à ${hour(d)}`;
  if (sameDay(d, new Date(now.getTime() - 86_400_000))) return `Hier à ${hour(d)}`;
  return capitalize(d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }));
}

/** « jeudi 24 décembre à 10 h 30 ». */
function dayTime(d: Date): string {
  return `${d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' })} à ${hour(d)}`;
}

function capitalize(s: string): string {
  return s.charAt(0).toUpperCase() + s.slice(1);
}

/** Date locale au format ISO sans fuseau, comme l'attend LocalDateTime cote Java. */
function localIso(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}:00`;
}

/** Variation sous 2 % : consideree comme stable (exportee pour les tests). */
export function toInsights(
  trends: ApiTrend[],
  alerts: { id: number; message: string; detectedAt: string }[],
): HealthInsights {
  return {
    trends: trends
      .filter((t) => t.averageValue !== null && MEASURE_LABELS[t.type])
      .map((t) => {
        const v = t.variation ?? 0;
        const direction = Math.abs(v) < 2 ? 'stable' : v > 0 ? 'up' : 'down';
        const pct = Math.round(Math.abs(v)).toLocaleString('fr-FR');
        return {
          type: t.type,
          title: MEASURE_LABELS[t.type].title,
          average: `${t.averageValue!.toLocaleString('fr-FR', { maximumFractionDigits: 1 })} ${MEASURE_LABELS[t.type].unit}`,
          change: direction === 'stable' ? 'stable' : `en ${direction === 'up' ? 'hausse' : 'baisse'} de ${pct} %`,
          direction,
          period: t.period,
        } satisfies Trend;
      }),
    alerts: [...alerts]
      .sort((a, b) => b.detectedAt.localeCompare(a.detectedAt))
      .map((a) => ({
        id: a.id,
        message: a.message,
        when: new Date(a.detectedAt).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' }),
      })),
  };
}
