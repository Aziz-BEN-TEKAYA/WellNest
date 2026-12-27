import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { BarDatum } from '../../../shared/ui';
import { formatFrNumber } from '../../../shared/pipes/fr-number.pipe';
import { addDays, formatMinutes, parseIsoDate, relativeDay, shortWeekday, toIsoDate } from '../../../shared/utils/dates';
import { conditionMaxIntensity, conditionsOf } from '../../../shared/utils/conditions';
import { ActivityApiService } from './activity-api.service';
import {
  ActivityGoal,
  ActivityRestriction,
  ActivitySession,
  ActivityType,
  CategoryActivityStats,
  DailyRecommendation,
  DailySummary,
  IntensityLevel,
  MobilityAlert,
  SedentaryPeriod,
} from './activity.models';

export interface ActivityIdea {
  id: number;
  name: string;
  effortLabel: string;
  /** Description du catalogue MS2 ; null si le type n'en a pas. */
  description: string | null;
  /** Note moyenne laissee par les seniors sur ce type de seance : « 4,5 sur 5 (3 avis) ». */
  rating: string | null;
}

export interface RecentActivity {
  id: number;
  name: string;
  day: string;
  durationMinutes: number;
  effortLabel: string;
  /** Mon avis sur la seance, null tant qu'il n'est pas donne. */
  feedback: { rating: number; comment: string | null; recommended: boolean | null } | null;
}

export interface CategoryBilan {
  name: string;
  sessions: number;
  minutes: number;
  km: number;
}

/** Tout ce qu'affiche la page « Mon activite », deja mis en forme. */
export interface ActivityDashboard {
  today: { steps: number; distanceKm: number; activeMinutes: number; sedentaryMinutes: number } | null;
  stepGoal: number | null;
  /** Objectifs actifs et consignes, pour les gerer sur la page. */
  goals: ActivityGoal[];
  restrictions: ActivityRestriction[];
  todayPercent: number | null;
  bestDay: { steps: number; label: string } | null;
  week: BarDatum[];
  alert: { id: number; title: string; text: string } | null;
  ideas: ActivityIdea[];
  ideasSubtitle: string;
  /** Precautions tirees des antecedents du dossier sante : « Arthrose » -> « Préférez les activités sans choc… ». */
  healthAdvice: { condition: string; advice: string }[];
  recent: RecentActivity[];
  /** true : les idees viennent du calcul de MS2 (/recommendations/daily), false : calcul local de secours. */
  ideasFromServer: boolean;
  /** Bilan des 30 derniers jours par type d'activite (minutes), du plus pratique au moins pratique. */
  byCategory: { bars: BarDatum[]; lines: CategoryBilan[] };
  /** Jours actifs d'affilee (pas >= objectif, ou >= 3 000 sans objectif). */
  streak: { days: number; threshold: number };
  /** Les 7 derniers jours, compares aux objectifs de la semaine. */
  weekProgress: { minutes: number; minutesGoal: number; minutesGoalIsDefault: boolean; sessions: number; sessionsGoal: number | null };
  /** Moments assis d'une heure ou plus sur les 7 derniers jours, du plus recent au plus ancien. */
  /** start / end : valeurs brutes (AAAA-MM-JJTHH:MM) pour corriger le moment. */
  sitting: { id: number; day: string; hours: string; minutes: number; start: string; end: string }[];
  /** Tout a echoue : la page affiche l'erreur generale. */
  allFailed: boolean;
  /** Parties qui n'ont pas pu etre chargees (service injoignable, erreur...) */
  failedParts: string[];
}

/** Seuil d'un « jour actif » quand la personne n'a pas d'objectif de pas. */
const ACTIVE_DAY_STEPS = 3000;
/** Recommandation de l'OMS pour les plus de 65 ans : 150 minutes d'activite moderee par semaine. */
const WHO_WEEKLY_MINUTES = 150;
const SITTING_ALERT_MINUTES = 60;

const INTENSITY_ORDER: IntensityLevel[] = ['LOW', 'MODERATE', 'HIGH'];
const INTENSITY_LABEL: Record<IntensityLevel, string> = { LOW: 'Facile', MODERATE: 'Moyen', HIGH: 'Soutenu' };
const IDEA_EFFORT: Record<IntensityLevel, string> = { LOW: 'effort doux', MODERATE: 'effort modéré', HIGH: 'effort soutenu' };

/**
 * Facade (patron GoF) : combine les appels au microservice et produit le modele de la page.
 * La page n'appelle que load() et ne connait ni HTTP ni les regles de calcul.
 */
@Injectable({ providedIn: 'root' })
export class ActivityDashboardFacade {
  private readonly api = inject(ActivityApiService);
  private readonly user = inject(CurrentUserService);

  load(today = new Date()): Observable<ActivityDashboard> {
    const userId = this.user.userId();
    const failed: string[] = [];
    const safe = <T>(source: Observable<T>, fallback: T, part: string): Observable<T> =>
      source.pipe(
        catchError(() => {
          failed.push(part);
          return of(fallback);
        }),
      );

    const monthStart = toIsoDate(addDays(today, -29));
    const weekStart = toIsoDate(addDays(today, -6));
    const corePartCount = 6;
    return forkJoin({
      summaries: safe(
        this.api.dailySummaries(userId, toIsoDate(addDays(today, -29)), toIsoDate(today)),
        [] as DailySummary[],
        'les pas',
      ),
      goals: safe(this.api.activeGoals(userId), [] as ActivityGoal[], 'les objectifs'),
      alerts: safe(this.api.alerts(userId, 'NEW'), [] as MobilityAlert[], 'les alertes'),
      types: safe(this.api.suitableActivityTypes(), [] as ActivityType[], "les idées d'activités"),
      restrictions: safe(this.api.restrictions(userId), [] as ActivityRestriction[], 'les consignes'),
      sessions: safe(this.api.sessions(userId), [] as ActivitySession[], 'les dernières activités'),
      // Dossier sante indisponible : les idees restent celles des consignes, sans message d'erreur.
      history: this.api.healthHistory(userId).pipe(catchError(() => of([] as string[]))),
      // Recommandations de MS2 indisponibles : on retombe sur le calcul local, sans message d'erreur.
      recommendation: this.api.dailyRecommendation(userId).pipe(catchError(() => of(null))),
      stats: safe(this.api.statsByCategory(userId, monthStart, toIsoDate(today)), [] as CategoryActivityStats[], 'le bilan par activité'),
      sitting: safe(this.api.sedentaryPeriods(userId, weekStart, toIsoDate(today)), [] as SedentaryPeriod[], 'les moments assis'),
    }).pipe(
      map((data) => {
        const dashboard = this.toDashboard(data, today, failed);
        dashboard.allFailed = failed.length >= corePartCount;
        return dashboard;
      }),
    );
  }

  private toDashboard(
    data: {
      summaries: DailySummary[];
      goals: ActivityGoal[];
      alerts: MobilityAlert[];
      types: ActivityType[];
      restrictions: ActivityRestriction[];
      sessions: ActivitySession[];
      history: string[];
      recommendation?: DailyRecommendation | null;
      stats?: CategoryActivityStats[];
      sitting?: SedentaryPeriod[];
    },
    today: Date,
    failedParts: string[],
  ): ActivityDashboard {
    const byDate = new Map(data.summaries.map((s) => [s.date, s]));
    const todaySummary = byDate.get(toIsoDate(today)) ?? null;
    const stepGoal = data.goals.find((g) => g.goalType === 'DAILY_STEPS')?.targetValue ?? null;

    const week: BarDatum[] = Array.from({ length: 7 }, (_, i) => {
      const day = addDays(today, i - 6);
      const steps = byDate.get(toIsoDate(day))?.steps ?? 0;
      return { label: i === 6 ? "Aujourd'hui" : shortWeekday(day), value: steps, display: formatFrNumber(steps) };
    });

    const best = data.summaries.reduce<DailySummary | null>((top, s) => (!top || s.steps > top.steps ? s : top), null);

    return {
      today: todaySummary && {
        steps: todaySummary.steps,
        distanceKm: Math.round(todaySummary.distanceMeters / 100) / 10,
        activeMinutes: todaySummary.activeMinutes,
        sedentaryMinutes: todaySummary.sedentaryMinutes,
      },
      stepGoal,
      goals: data.goals,
      restrictions: data.restrictions,
      todayPercent: todaySummary && stepGoal ? (todaySummary.steps / stepGoal) * 100 : null,
      bestDay:
        best && best.steps > 0
          ? {
              steps: best.steps,
              label: `le ${new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }).format(parseIsoDate(best.date))}`,
            }
          : null,
      week,
      alert: this.toAlert(data.alerts[0]),
      ...this.toIdeas(data.types, data.restrictions, data.history),
      ...this.fromRecommendation(data.recommendation ?? null, data.history),
      recent: [...data.sessions]
        .sort((a, b) => b.startTime.localeCompare(a.startTime))
        .slice(0, 5)
        .map((s) => ({
          id: s.id,
          name: s.activityTypeName,
          day: relativeDay(new Date(s.startTime), today),
          durationMinutes: s.durationMinutes,
          effortLabel: effortLabel(s),
          feedback: s.feedbackRating
            ? { rating: s.feedbackRating, comment: s.feedbackComment ?? null, recommended: s.feedbackRecommended ?? null }
            : null,
        })),
      byCategory: toBilan(data.stats ?? []),
      streak: toStreak(byDate, stepGoal, today),
      weekProgress: toWeek(data, today),
      sitting: (data.sitting ?? [])
        .filter((p) => p.durationMinutes >= SITTING_ALERT_MINUTES)
        .sort((a, b) => b.startTime.localeCompare(a.startTime))
        .slice(0, 5)
        .map((p) => {
          const start = new Date(p.startTime);
          const end = p.endTime ? new Date(p.endTime) : new Date(start.getTime() + p.durationMinutes * 60000);
          return {
            id: p.id,
            day: relativeDay(start, today),
            hours: `${frHour(start)} – ${frHour(end)}`,
            minutes: p.durationMinutes,
            start: p.startTime.slice(0, 16),
            end: p.endTime ? p.endTime.slice(0, 16) : localInput(end),
          };
        }),
      allFailed: false,
      failedParts,
    };
  }

  /**
   * Idees calculees par MS2 (consignes, alertes, nuits difficiles via Kafka, sante via Feign) ;
   * sans reponse, les idees locales de toIdeas() restent affichees.
   */
  private fromRecommendation(
    rec: DailyRecommendation | null,
    history: string[] = [],
  ): Partial<Pick<ActivityDashboard, 'ideas' | 'ideasSubtitle'>> & { ideasFromServer: boolean } {
    // MS2 ne lit pas les antecedents texte du dossier sante : on applique ici la meme limite d'effort.
    const cap = conditionMaxIntensity(history);
    const allowed = (rec?.activities ?? []).filter((a) => !cap || INTENSITY_ORDER.indexOf(a.intensity) <= INTENSITY_ORDER.indexOf(cap));
    if (!rec || !allowed.length) return { ideasFromServer: false };
    const ideas = allowed.slice(0, 3).map((a) => ({
      id: a.id,
      name: a.name,
      effortLabel: `${a.categoryName}, ${IDEA_EFFORT[a.intensity]}`,
      description: null,
      rating: a.averageRating && a.reviewCount
        ? `${formatFrNumber(Math.round(a.averageRating * 10) / 10)} sur 5 (${a.reviewCount} avis)`
        : null,
    }));
    // « mesuree le 2026-12-25 » -> « mesuree le 25/12/2026 »
    const reasons = rec.reasons.filter(Boolean).map((r) => r.replace(/(\d{4})-(\d{2})-(\d{2})/g, '$3/$2/$1'));
    return {
      ideas,
      ideasSubtitle: reasons.length ? `Choisies pour aujourd'hui : ${reasons.join(' ; ')}.` : 'Choisies pour vous aujourd\'hui.',
      ideasFromServer: true,
    };
  }

  private toAlert(alert?: MobilityAlert): ActivityDashboard['alert'] {
    if (!alert) return null;
    const observed = formatFrNumber(Math.round(alert.observedValue));
    const baseline = formatFrNumber(Math.round(alert.baselineValue));
    return { id: alert.id, ...this.alertText(alert.alertType, observed, baseline) };
  }

  private alertText(type: MobilityAlert['alertType'], observed: string, baseline: string): { title: string; text: string } {
    switch (type) {
      case 'STEP_DROP':
        return {
          title: "Un peu moins d'activité cette semaine",
          text: `En moyenne ${observed} pas par jour, contre ${baseline} d'habitude. Ce n'est pas grave : une courte marche après le déjeuner peut vous faire du bien.`,
        };
      case 'SEDENTARY_INCREASE':
        return {
          title: 'Plus de temps assis que d\'habitude',
          text: `Environ ${observed} minutes assises par jour, contre ${baseline} d'habitude. Pensez à vous lever quelques minutes toutes les heures.`,
        };
      default:
        return {
          title: "Un peu moins d'activité ces derniers jours",
          text: 'Vos minutes actives ont baissé. Une activité douce que vous aimez peut vous aider à reprendre le rythme.',
        };
    }
  }

  private toIdeas(
    types: ActivityType[],
    restrictions: ActivityRestriction[],
    history: string[] = [],
  ): Pick<ActivityDashboard, 'ideas' | 'ideasSubtitle' | 'healthAdvice'> {
    const excluded = new Set(restrictions.flatMap((r) => r.excludedCategories.map((c) => c.id)));
    // Antecedents du dossier sante (cardiaque, arthrose…) : ils limitent l'effort comme une consigne.
    const fromHistory = conditionMaxIntensity(history);
    const maxLevels = [...restrictions.map((r) => r.maxIntensity), fromHistory].filter((m): m is IntensityLevel => !!m);
    const maxIndex = maxLevels.length ? Math.min(...maxLevels.map((m) => INTENSITY_ORDER.indexOf(m))) : 2;

    const ideas = types
      .filter((t) => !excluded.has(t.categoryId) && INTENSITY_ORDER.indexOf(t.intensity) <= maxIndex)
      .sort((a, b) => INTENSITY_ORDER.indexOf(a.intensity) - INTENSITY_ORDER.indexOf(b.intensity))
      .slice(0, 3)
      .map((t) => ({
        id: t.id,
        name: t.name,
        effortLabel: `${t.categoryName}, ${IDEA_EFFORT[t.intensity]}`,
        description: t.description?.trim() || null,
        rating: null,
      }));

    const notes = restrictions.map((r) => r.notes).filter(Boolean);
    const basis = [restrictions.length ? 'vos consignes' : '', fromHistory ? 'vos antécédents' : ''].filter(Boolean).join(' et ');
    const ideasSubtitle = basis
      ? `Choisies selon ${basis}${notes.length ? ' : ' + notes.join(' ; ') : ''}.`
      : 'Activités adaptées aux retraités, à faire à votre rythme.';
    const healthAdvice = conditionsOf(history)
      .filter((r) => r.activity)
      .map((r) => ({ condition: r.name, advice: r.activity!.advice }));
    return { ideas, ideasSubtitle, healthAdvice };
  }
}

function effortLabel(session: ActivitySession): string {
  const effort = session.perceivedEffort;
  if (effort >= 7) return 'Soutenu';
  if (effort >= 4) return 'Moyen';
  if (effort >= 1) return 'Facile';
  return INTENSITY_LABEL[session.intensity];
}

function toBilan(stats: CategoryActivityStats[]): ActivityDashboard['byCategory'] {
  const lines = [...stats]
    .filter((s) => s.sessionCount > 0)
    .sort((a, b) => b.totalMinutes - a.totalMinutes)
    .map((s) => ({
      name: s.categoryName,
      sessions: s.sessionCount,
      minutes: s.totalMinutes,
      km: Math.round((s.totalDistanceMeters ?? 0) / 100) / 10,
    }));
  return {
    lines,
    bars: lines.map((l) => ({ label: l.name, value: l.minutes, display: formatMinutes(l.minutes) })),
  };
}

/** Jours actifs d'affilee jusqu'a aujourd'hui ; une journee pas encore atteinte ne casse pas la serie. */
function toStreak(byDate: Map<string, DailySummary>, stepGoal: number | null, today: Date): ActivityDashboard['streak'] {
  const threshold = stepGoal ?? ACTIVE_DAY_STEPS;
  const active = (d: Date) => (byDate.get(toIsoDate(d))?.steps ?? 0) >= threshold;
  let day = active(today) ? today : addDays(today, -1);
  let days = 0;
  while (days < 30 && active(day)) {
    days++;
    day = addDays(day, -1);
  }
  return { days, threshold };
}

function toWeek(
  data: { summaries: DailySummary[]; goals: ActivityGoal[]; sessions: ActivitySession[] },
  today: Date,
): ActivityDashboard['weekProgress'] {
  const start = toIsoDate(addDays(today, -6));
  const end = toIsoDate(today);
  const inWeek = (iso: string) => iso >= start && iso <= end;
  const minutesGoal = data.goals.find((g) => g.goalType === 'WEEKLY_ACTIVE_MINUTES')?.targetValue ?? null;
  return {
    minutes: data.summaries.filter((s) => inWeek(s.date)).reduce((sum, s) => sum + (s.activeMinutes ?? 0), 0),
    minutesGoal: minutesGoal ?? WHO_WEEKLY_MINUTES,
    minutesGoalIsDefault: minutesGoal === null,
    sessions: data.sessions.filter((s) => inWeek(s.startTime.slice(0, 10))).length,
    sessionsGoal: data.goals.find((g) => g.goalType === 'SESSIONS_PER_WEEK')?.targetValue ?? null,
  };
}

function frHour(d: Date): string {
  return d.getMinutes() ? `${d.getHours()} h ${String(d.getMinutes()).padStart(2, '0')}` : `${d.getHours()} h`;
}


/** Date locale au format d'un champ datetime-local (AAAA-MM-JJTHH:MM). */
function localInput(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
