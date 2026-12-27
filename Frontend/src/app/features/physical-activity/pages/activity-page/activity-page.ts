import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { BarChart, Icon, Notice, PageHeader, ProgressBar, ProgressRing, StatCard } from '../../../../shared/ui';
import { FrNumberPipe } from '../../../../shared/pipes/fr-number.pipe';
import { formatMinutes, parseIsoDate, relativeDay } from '../../../../shared/utils/dates';
import { ActivityApiService } from '../../data-access/activity-api.service';
import { ActivityDashboard, ActivityDashboardFacade, RecentActivity } from '../../data-access/activity-dashboard.facade';
import { GoalsAndLimits } from '../../ui/goals-and-limits';

type State =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'ready'; data: ActivityDashboard };

/** Maquette 04 et 05 : « Mon activite ». Donnees reelles du microservice Physical Activity. */
@Component({
  selector: 'wn-activity-page',
  imports: [RouterLink, PageHeader, StatCard, Notice, BarChart, ProgressBar, ProgressRing, Icon, FrNumberPipe, GoalsAndLimits],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './activity-page.html',
  styleUrl: './activity-page.scss',
})
export class ActivityPage {
  private readonly facade = inject(ActivityDashboardFacade);
  private readonly destroyRef = inject(DestroyRef);
  private readonly api = inject(ActivityApiService);
  protected readonly sessionMessage = signal<string | null>(null);

  /** ?ajout=<nom> apres l'enregistrement d'une activite (liaison automatique des query params). */
  readonly ajout = input<string>();
  /** ?modifie=<nom> apres la modification d'une activite. */
  readonly modifie = input<string>();
  /** ?pas=AAAA-MM-JJ apres l'enregistrement des pas d'une journee. */
  readonly pas = input<string>();
  protected readonly savedDay = computed(() => {
    const day = this.pas();
    return day && /^\d{4}-\d{2}-\d{2}$/.test(day) ? relativeDay(parseIsoDate(day)) : null;
  });

  protected readonly state = signal<State>({ status: 'loading' });
  protected readonly data = computed(() => {
    const state = this.state();
    return state.status === 'ready' ? state.data : null;
  });
  protected readonly formatMinutes = formatMinutes;

  constructor() {
    this.reload();
  }

  protected reload(): void {
    this.state.set({ status: 'loading' });
    this.facade
      .load()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (data) =>
          this.state.set(data.allFailed ? { status: 'error' } : { status: 'ready', data }),
        error: () => this.state.set({ status: 'error' }),
      });
  }

  /** Recharge sans repasser par « Chargement… » (apres un objectif, une consigne ou une seance modifies). */
  protected refresh(): void {
    this.facade
      .load()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (data) => this.state.set({ status: 'ready', data }) });
  }

  // ---------- Alerte de mobilite : la personne la prend en compte ou l'ecarte (PATCH /alerts/{id}/status)
  protected readonly alertBusy = signal(false);
  protected readonly alertMessage = signal<string | null>(null);

  protected handleAlert(id: number, status: 'ACKNOWLEDGED' | 'DISMISSED'): void {
    this.alertBusy.set(true);
    this.api.changeAlertStatus(id, status).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.alertBusy.set(false);
        this.alertMessage.set(status === 'ACKNOWLEDGED' ? 'Alerte prise en compte.' : 'Alerte retirée.');
        this.refresh();
      },
      error: () => {
        this.alertBusy.set(false);
        this.alertMessage.set('L’alerte n’a pas pu être mise à jour. Réessayez plus tard.');
      },
    });
  }

  // ---------- Avis sur une seance (MS2 publie l'evenement Kafka session-reviewed)
  protected readonly feedbackFor = signal<number | null>(null);
  protected readonly rating = signal(0);
  protected readonly savingFeedback = signal(false);

  protected openFeedback(id: number): void {
    this.feedbackFor.set(this.feedbackFor() === id ? null : id);
    this.rating.set(0);
  }

  protected saveFeedback(activity: RecentActivity, comment: string, recommended: boolean): void {
    this.savingFeedback.set(true);
    this.api.giveFeedback(activity.id, { rating: this.rating(), comment: comment.trim() || null, recommended }).subscribe({
      next: () => {
        this.savingFeedback.set(false);
        this.feedbackFor.set(null);
        this.sessionMessage.set(`Merci ! Votre avis sur « ${activity.name} » aide à mieux choisir les activités proposées.`);
        this.refresh();
      },
      error: (e) => {
        this.savingFeedback.set(false);
        this.sessionMessage.set(e.error?.message ?? 'Votre avis n’a pas pu être enregistré pour le moment.');
      },
    });
  }

  protected weekPercent(d: ActivityDashboard): number {
    return Math.min(100, (d.weekProgress.minutes / d.weekProgress.minutesGoal) * 100);
  }

  protected streakCheer(days: number): string {
    if (days >= 7) return 'Une semaine entière, bravo !';
    if (days >= 3) return 'Belle série, continuez !';
    if (days >= 1) return 'C’est un bon début.';
    return 'Une petite marche aujourd’hui lance la série.';
  }

  protected deleteSession(activity: RecentActivity): void {
    if (!confirm(`Supprimer « ${activity.name} » (${activity.day}) de votre historique ?`)) return;
    this.api.deleteSession(activity.id).subscribe({
      next: () => {
        this.sessionMessage.set(`« ${activity.name} » a été supprimée.`);
        this.refresh();
      },
      error: (e) => this.sessionMessage.set(e.error?.message ?? 'Suppression impossible pour le moment.'),
    });
  }

}
