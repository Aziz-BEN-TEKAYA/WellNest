import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { BarDatum } from '../../../shared/ui';
import { formatFrNumber } from '../../../shared/pipes/fr-number.pipe';
import { addDays, parseIsoDate, relativeDay, shortWeekday, toIsoDate } from '../../../shared/utils/dates';
import { conditionMaxIntensity, conditionsOf } from '../../../shared/utils/conditions';
import { ActivityApiService } from './activity-api.service';
import {
  ActivityGoal,
  ActivityRestriction,
  ActivitySession,
  ActivityType,
  DailySummary,
  IntensityLevel,
  MobilityAlert,
} from './activity.models';

export interface ActivityIdea {
  id: number;
  name: string;
  effortLabel: string;
  description: string;
}

export interface RecentActivity {
  id: number;
  name: string;
  day: string;
  durationMinutes: number;
  effortLabel: string;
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
  alert: { title: string; text: string } | null;
  ideas: ActivityIdea[];
  ideasSubtitle: string;
  /** Precautions tirees des antecedents du dossier sante : « Arthrose » -> « Préférez les activités sans choc… ». */
  healthAdvice: { condition: string; advice: string }[];
  recent: RecentActivity[];
  /** Parties qui n'ont pas pu etre chargees (service injoignable, erreur...) */
  failedParts: string[];
}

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
    }).pipe(map((data) => this.toDashboard(data, today, failed)));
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
      recent: [...data.sessions]
        .sort((a, b) => b.startTime.localeCompare(a.startTime))
        .slice(0, 3)
        .map((s) => ({
          id: s.id,
          name: s.activityTypeName,
          day: relativeDay(new Date(s.startTime), today),
          durationMinutes: s.durationMinutes,
          effortLabel: effortLabel(s),
        })),
      failedParts,
    };
  }

  private toAlert(alert?: MobilityAlert): ActivityDashboard['alert'] {
    if (!alert) return null;
    const observed = formatFrNumber(Math.round(alert.observedValue));
    const baseline = formatFrNumber(Math.round(alert.baselineValue));
    switch (alert.alertType) {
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
        description: t.description ?? `Une activité de la catégorie « ${t.categoryName} », adaptée à votre rythme.`,
      }));

    const notes = restrictions.map((r) => r.notes).filter(Boolean);
    const basis = [restrictions.length ? 'vos consignes' : '', fromHistory ? 'vos antécédents' : ''].filter(Boolean).join(' et ');
    const ideasSubtitle = basis
      ? `Choisies selon ${basis}${notes.length ? ' : ' + notes.join(' ; ') : ''}.`
      : 'Activités adaptées aux seniors, à faire à votre rythme.';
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
