import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { formatFrNumber } from '../../../shared/pipes/fr-number.pipe';
import { IconName, Tone } from '../../../shared/ui';
import { formatMinutes, parseIsoDate, relativeDay, toIsoDate } from '../../../shared/utils/dates';

export interface TodayCard {
  icon: IconName;
  tone: Tone;
  title: string;
  value: string;
  caption: string;
  link: string;
  /** false si la valeur est un texte (statut d'une commande...) */
  numeric?: boolean;
  /** Barre de progression (pas) en % */
  progress?: number;
  /** Verres d'eau : bus / objectif */
  glasses?: { drunk: number; goal: number };
}

export interface HomeSummary {
  /** Resume du jour redige par l'AI Engine ; null s'il n'y en a pas encore. */
  dailySummary: string | null;
  cards: TodayCard[];
}

/* Formes minimales des reponses : l'accueil ne depend pas du code des autres pages. */
interface DailySummaryDto { steps: number }
interface ActivityGoalDto { goalType: string; targetValue: number }
interface SessionDto { durationMinutes: number }
interface WaterDto { quantiteEau: number }
interface MealDto { caloriesTotales: number }
interface NutritionGoalDto { objectifCalories: number; objectifEau: number; statut: string }
interface SleepRecordDto { sleepDate: string; durationMinutes: number | null; sleepQuality: number | null }
interface OrderDto { id: number; orderDate: string; status: string }
interface DailyReportDto { summary: string }

const GLASS_ML = 250;
const UNAVAILABLE = 'Indisponible pour le moment';
const ORDER_STATUS: Record<string, string> = {
  PENDING: 'En attente de paiement',
  PAYMENT_FAILED: 'Paiement refusé',
  PAID: 'Payée',
  PREPARING: 'En préparation',
  SHIPPED: 'Expédiée',
  DELIVERED: 'Livrée',
  CANCELLED: 'Annulée',
};

/**
 * Accueil : resume du jour (AI Engine) et une carte par microservice, avec les vraies donnees.
 * Chaque appel est independant : si un microservice est arrete, seule sa carte affiche
 * « Indisponible pour le moment », le reste de l'accueil s'affiche normalement.
 */
@Injectable({ providedIn: 'root' })
export class HomeDataService {
  private readonly http = inject(HttpClient);
  private readonly user = inject(CurrentUserService);
  private readonly api = inject(APP_CONFIG).apiBaseUrl;

  load(): Observable<HomeSummary> {
    const userId = this.user.userId();
    const today = toIsoDate(new Date());
    const day = { userId, from: today, to: today };

    return forkJoin({
      report: this.get<DailyReportDto>(`/api/v1/ai/users/${encodeURIComponent(userId)}/daily-report`),
      steps: this.get<DailySummaryDto[]>('/api/v1/activity/daily', day),
      activityGoals: this.get<ActivityGoalDto[]>('/api/v1/activity/goals', { userId, activeOnly: true }),
      sessions: this.get<SessionDto[]>('/api/v1/activity/sessions', day),
      water: this.get<WaterDto[]>('/api/nutrition/water', { userId, date: today }),
      meals: this.get<MealDto[]>('/api/nutrition/meals', { userId, date: today }),
      nutritionGoals: this.get<NutritionGoalDto[]>('/api/nutrition/goals', { userId }),
      sleep: this.get<{ content: SleepRecordDto[] }>('/api/v1/sleep-wellness/sleep-records', { size: 1 }, { 'X-User-Id': userId }),
      orders: this.get<OrderDto[]>('/api/v1/store/orders', { buyerUserId: userId }),
    }).pipe(
      map((r) => {
        const nutritionGoal = r.nutritionGoals?.find((g) => g.statut === 'ACTIF') ?? null;
        return {
          dailySummary: r.report?.summary ?? null,
          cards: [
            stepsCard(r.steps, r.activityGoals),
            sessionsCard(r.sessions),
            waterCard(r.water, nutritionGoal, r.nutritionGoals !== null),
            mealsCard(r.meals, nutritionGoal),
            sleepCard(r.sleep?.content ?? null),
            orderCard(r.orders),
          ],
        };
      }),
    );
  }

  /** GET qui ne fait jamais echouer l'accueil : null si le microservice ne repond pas (ou 404). */
  private get<T>(path: string, params: Record<string, string | number | boolean> = {}, headers: Record<string, string> = {}): Observable<T | null> {
    return this.http.get<T>(`${this.api}${path}`, { params, headers }).pipe(catchError(() => of(null)));
  }
}

function stepsCard(days: DailySummaryDto[] | null, goals: ActivityGoalDto[] | null): TodayCard {
  const card: TodayCard = { icon: 'walk', tone: 'activity', title: 'Mes pas', value: '—', caption: UNAVAILABLE, link: '/activite' };
  if (days === null) return card;
  const goal = goals?.find((g) => g.goalType === 'DAILY_STEPS')?.targetValue ?? null;
  if (!days.length) {
    return { ...card, caption: 'Pas encore notés aujourd’hui', link: '/activite/mes-pas' };
  }
  const steps = days[0].steps;
  return {
    ...card,
    value: formatFrNumber(steps),
    caption: goal ? `Objectif : ${formatFrNumber(goal)} pas` : 'Aujourd’hui',
    progress: goal ? Math.min(100, Math.round((steps / goal) * 100)) : undefined,
  };
}

function sessionsCard(sessions: SessionDto[] | null): TodayCard {
  const card: TodayCard = { icon: 'clock', tone: 'activity', title: 'Mes activités', value: '—', caption: UNAVAILABLE, link: '/activite' };
  if (sessions === null) return card;
  if (!sessions.length) return { ...card, value: '0 min', caption: 'Aucune activité aujourd’hui', link: '/activite/ajouter' };
  const minutes = sessions.reduce((s, x) => s + (x.durationMinutes ?? 0), 0);
  return { ...card, value: formatMinutes(minutes), caption: `${sessions.length} activité${sessions.length > 1 ? 's' : ''} aujourd’hui` };
}

function waterCard(water: WaterDto[] | null, goal: NutritionGoalDto | null, goalsLoaded: boolean): TodayCard {
  const card: TodayCard = { icon: 'droplet', tone: 'water', title: 'Eau bue', value: '—', caption: UNAVAILABLE, link: '/repas-et-eau' };
  if (water === null) return card;
  const drunk = Math.floor(water.reduce((s, w) => s + w.quantiteEau, 0) / GLASS_ML);
  const goalGlasses = goal ? Math.ceil(goal.objectifEau / GLASS_ML) : null;
  return {
    ...card,
    value: `${drunk} verre${drunk > 1 ? 's' : ''}`,
    caption: goalGlasses ? `Objectif : ${goalGlasses} verres` : goalsLoaded ? 'Pas d’objectif en cours' : 'Aujourd’hui',
    glasses: goalGlasses ? { drunk: Math.min(drunk, goalGlasses), goal: goalGlasses } : undefined,
  };
}

function mealsCard(meals: MealDto[] | null, goal: NutritionGoalDto | null): TodayCard {
  const card: TodayCard = { icon: 'leaf', tone: 'water', title: 'Mes repas', value: '—', caption: UNAVAILABLE, link: '/repas-et-eau' };
  if (meals === null) return card;
  if (!meals.length) return { ...card, value: '0 kcal', caption: 'Aucun repas noté aujourd’hui' };
  const kcal = Math.round(meals.reduce((s, m) => s + (m.caloriesTotales ?? 0), 0));
  const count = `${meals.length} repas`;
  return {
    ...card,
    value: `${formatFrNumber(kcal)} kcal`,
    caption: goal ? `${count} · objectif ${formatFrNumber(goal.objectifCalories)} kcal` : count,
  };
}

function sleepCard(records: SleepRecordDto[] | null): TodayCard {
  const card: TodayCard = { icon: 'moon', tone: 'sleep', title: 'Mon sommeil', value: '—', caption: UNAVAILABLE, link: '/sommeil-et-humeur' };
  if (records === null) return card;
  const last = records[0];
  if (!last) return { ...card, caption: 'Aucune nuit enregistrée' };
  const when = relativeDay(parseIsoDate(last.sleepDate));
  const quality = last.sleepQuality ? ` · qualité ${last.sleepQuality}/5` : '';
  return {
    ...card,
    value: last.durationMinutes ? formatMinutes(last.durationMinutes) : '—',
    caption: `${when}${quality}`,
  };
}

function orderCard(orders: OrderDto[] | null): TodayCard {
  const card: TodayCard = { icon: 'package', tone: 'home', title: 'Ma commande', value: '—', caption: UNAVAILABLE, link: '/boutique/commandes', numeric: false };
  if (orders === null) return card;
  if (!orders.length) return { ...card, value: 'Aucune commande', caption: 'Découvrir la boutique', link: '/boutique' };
  const last = [...orders].sort((a, b) => b.orderDate.localeCompare(a.orderDate))[0];
  return { ...card, value: ORDER_STATUS[last.status] ?? last.status, caption: `Commande n° ${last.id}` };
}
