import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';

export type MoodLevel = 'VERY_GOOD' | 'GOOD' | 'NEUTRAL' | 'NOT_GREAT' | 'BAD';
export type RelaxationType = 'BREATHING' | 'MEDITATION' | 'RELAXATION' | 'STRETCHING' | 'MUSIC';
export type ReminderType = 'SLEEP_LOG' | 'MOOD_LOG' | 'STRESS_LOG' | 'RELAXATION';

/** Rappel quotidien de saisie (MS4 /wellness-reminders) ; reminderTime au format « 08:00:00 ». */
export interface WellnessReminder {
  id: number;
  reminderType: ReminderType;
  reminderTime: string;
  enabled: boolean;
}

/** Libelle, heure proposee et texte du rappel, pour chaque type. */
export const REMINDER_KINDS: Record<ReminderType, { label: string; defaultTime: string; prompt: string }> = {
  SLEEP_LOG: { label: 'Noter ma nuit', defaultTime: '08:00', prompt: 'notez comment vous avez dormi cette nuit.' },
  MOOD_LOG: { label: 'Noter mon humeur', defaultTime: '10:00', prompt: 'dites-nous comment vous vous sentez aujourd’hui.' },
  STRESS_LOG: { label: 'Noter mon stress', defaultTime: '18:00', prompt: 'notez votre niveau de stress du jour.' },
  RELAXATION: { label: 'Moment de détente', defaultTime: '21:00', prompt: 'prenez quelques minutes pour vous détendre.' },
};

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
  /** Rappels quotidiens, tries par heure. */
  reminders: WellnessReminder[];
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
      reminders: this.http
        .get<WellnessReminder[]>(`${this.baseUrl}/wellness-reminders`, { headers: this.headers() })
        .pipe(map((l) => [...l].sort((a, b) => a.reminderTime.localeCompare(b.reminderTime)))),
    });
  }

  /** time : valeur d'un champ heure (« 08:00 »). */
  addReminder(reminderType: ReminderType, time: string): Observable<WellnessReminder> {
    return this.http.post<WellnessReminder>(
      `${this.baseUrl}/wellness-reminders`,
      { reminderType, reminderTime: `${time}:00`, enabled: true },
      { headers: this.headers() },
    );
  }

  /** Changer l'heure ou mettre en pause / reactiver (MS4 attend le rappel complet). */
  updateReminder(reminder: WellnessReminder, changes: { time?: string; enabled?: boolean }): Observable<WellnessReminder> {
    return this.http.put<WellnessReminder>(
      `${this.baseUrl}/wellness-reminders/${reminder.id}`,
      {
        reminderType: reminder.reminderType,
        reminderTime: changes.time ? `${changes.time}:00` : reminder.reminderTime,
        enabled: changes.enabled ?? reminder.enabled,
      },
      { headers: this.headers() },
    );
  }

  /** Supprime une saisie (nuit, humeur, stress ou detente notee par erreur). */
  deleteEntry(kind: 'sleep-records' | 'mood-entries' | 'stress-entries' | 'wellness-activities', id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${kind}/${id}`, { headers: this.headers() });
  }

  deleteReminder(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/wellness-reminders/${id}`, { headers: this.headers() });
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

/**
 * Rappels actifs dont l'heure est passee aujourd'hui et dont la saisie n'est pas encore faite :
 * MS4 enregistre les rappels sans les envoyer, c'est la page qui les affiche au bon moment.
 */
export function dueReminders(day: SleepWellness, now: Date): WellnessReminder[] {
  const today = isoDate(now);
  const clock = `${pad(now.getHours())}:${pad(now.getMinutes())}:00`;
  const done: Record<ReminderType, boolean> = {
    SLEEP_LOG: day.nights.some((n) => n.sleepDate === today),
    MOOD_LOG: day.mood !== null,
    STRESS_LOG: day.stress !== null,
    RELAXATION: day.relaxations.some((r) => r.activityDate.startsWith(today)),
  };
  const seen = new Set<ReminderType>();
  return day.reminders.filter((r) => {
    if (!r.enabled || r.reminderTime > clock || done[r.reminderType] || seen.has(r.reminderType)) return false;
    seen.add(r.reminderType);
    return true;
  });
}

/** « 08:00:00 » -> « 8 h », « 21:30:00 » -> « 21 h 30 ». */
export function formatReminderTime(time: string): string {
  return formatClock(`0000-00-00T${time}`);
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
