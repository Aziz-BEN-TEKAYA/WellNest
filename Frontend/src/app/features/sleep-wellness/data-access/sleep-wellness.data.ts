import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';

export type MoodLevel = 'VERY_GOOD' | 'GOOD' | 'NEUTRAL' | 'NOT_GREAT' | 'BAD';
export type RelaxationType = 'BREATHING' | 'MEDITATION' | 'RELAXATION' | 'STRETCHING' | 'MUSIC';

export interface SleepRecord {
  id: number;
  sleepDate: string;
  bedtime: string;
  wakeupTime: string;
  durationMinutes: number;
  sleepQuality: number;
  nightWakings: number | null;
  notes: string | null;
}

export interface MoodEntry {
  id: number;
  moodLevel: MoodLevel;
  recordedAt: string;
}

export interface StressEntry {
  id: number;
  stressLevel: number;
  recordedAt: string;
}

export interface RelaxationEntry {
  id: number;
  activityType: RelaxationType;
  durationMinutes: number;
  activityDate: string;
}

export interface SleepWellness {
  /** Nuits des 7 derniers jours (les plus recentes d'abord). */
  nights: SleepRecord[];
  /** Humeur et stress notes aujourd'hui (la derniere saisie), sinon null. */
  mood: MoodEntry | null;
  stress: StressEntry | null;
  /** Activites de detente des 7 derniers jours. */
  relaxations: RelaxationEntry[];
}

export interface NightInput {
  bedtime: string;
  wakeupTime: string;
  sleepQuality: number;
  nightWakings: number;
}

interface Page<T> {
  content: T[];
}

/** Donnees « Sommeil et humeur » servies par MS4 (/api/v1/sleep-wellness, utilisateur dans X-User-Id). */
@Injectable({ providedIn: 'root' })
export class SleepWellnessDataService {
  private readonly http = inject(HttpClient);
  private readonly user = inject(CurrentUserService);
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/v1/sleep-wellness`;

  load(now = new Date()): Observable<SleepWellness> {
    const today = isoDate(now);
    const weekAgo = isoDate(addDays(now, -6));
    const list = <T>(path: string, from: string, size: number) =>
      this.http
        .get<Page<T>>(`${this.baseUrl}/${path}`, { headers: this.headers(), params: { from, to: today, size } })
        .pipe(map((p) => p.content ?? []));
    return forkJoin({
      nights: list<SleepRecord>('sleep-records', weekAgo, 7),
      mood: list<MoodEntry>('mood-entries', today, 1).pipe(map((l) => l[0] ?? null)),
      stress: list<StressEntry>('stress-entries', today, 1).pipe(map((l) => l[0] ?? null)),
      relaxations: list<RelaxationEntry>('wellness-activities', weekAgo, 50),
    });
  }

  /** Une seule humeur par jour : la saisie du jour est modifiee si elle existe. */
  saveMood(moodLevel: MoodLevel, existing: MoodEntry | null): Observable<MoodEntry> {
    return this.upsert('mood-entries', { moodLevel, recordedAt: existing?.recordedAt ?? localDateTime(new Date()) }, existing?.id);
  }

  saveStress(stressLevel: number, existing: StressEntry | null): Observable<StressEntry> {
    return this.upsert('stress-entries', { stressLevel, recordedAt: existing?.recordedAt ?? localDateTime(new Date()) }, existing?.id);
  }

  saveNight(night: NightInput, existing?: SleepRecord): Observable<SleepRecord> {
    return this.upsert('sleep-records', { ...night, notes: existing?.notes ?? null }, existing?.id);
  }

  addRelaxation(activityType: RelaxationType, durationMinutes: number): Observable<RelaxationEntry> {
    return this.http.post<RelaxationEntry>(
      `${this.baseUrl}/wellness-activities`,
      { activityType, durationMinutes, activityDate: localDateTime(new Date()) },
      { headers: this.headers() },
    );
  }

  private upsert<T>(path: string, body: object, id?: number): Observable<T> {
    const options = { headers: this.headers() };
    return id
      ? this.http.put<T>(`${this.baseUrl}/${path}/${id}`, body, options)
      : this.http.post<T>(`${this.baseUrl}/${path}`, body, options);
  }

  private headers(): Record<string, string> {
    return { 'X-User-Id': this.user.userId() };
  }
}

// ---------- Dates locales (MS4 attend des LocalDate / LocalDateTime sans fuseau) ----------

const pad = (n: number) => String(n).padStart(2, '0');

export function isoDate(d: Date): string {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function localDateTime(d: Date): string {
  return `${isoDate(d)}T${pad(d.getHours())}:${pad(d.getMinutes())}:00`;
}

export function addDays(d: Date, days: number): Date {
  const r = new Date(d);
  r.setDate(r.getDate() + days);
  return r;
}

/**
 * Coucher et reveil saisis en heures (« 22:45 », « 06:30 ») pour la nuit qui finit le jour donne :
 * un coucher plus tard que le reveil (ou a la meme heure) a eu lieu la veille.
 */
export function nightTimes(bed: string, wake: string, wakeDay: Date): { bedtime: string; wakeupTime: string } {
  const bedDay = bed >= wake ? addDays(wakeDay, -1) : wakeDay;
  return { bedtime: `${isoDate(bedDay)}T${bed}:00`, wakeupTime: `${isoDate(wakeDay)}T${wake}:00` };
}

/** 430 -> « 7 h 10 », 420 -> « 7 h ». */
export function formatDuration(minutes: number): string {
  const h = Math.floor(minutes / 60);
  const m = Math.round(minutes % 60);
  return m ? `${h} h ${pad(m)}` : `${h} h`;
}

/** « 2026-12-26T23:20:00 » -> « 23 h 20 ». */
export function formatClock(dateTime: string): string {
  const [h, m] = dateTime.slice(11, 16).split(':');
  return m === '00' ? `${Number(h)} h` : `${Number(h)} h ${m}`;
}

/** « 2026-12-26T23:20:00 » -> « 23:20 » (valeur d'un champ heure). */
export function clockValue(dateTime: string): string {
  return dateTime.slice(11, 16);
}
