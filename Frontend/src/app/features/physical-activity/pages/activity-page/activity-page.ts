import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { BarChart, Icon, Notice, PageHeader, ProgressRing, StatCard } from '../../../../shared/ui';
import { FrNumberPipe } from '../../../../shared/pipes/fr-number.pipe';
import { formatMinutes, parseIsoDate, relativeDay } from '../../../../shared/utils/dates';
import { ActivityDashboard, ActivityDashboardFacade } from '../../data-access/activity-dashboard.facade';

type State =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'ready'; data: ActivityDashboard };

/** Maquette 04 et 05 : « Mon activite ». Donnees reelles du microservice Physical Activity. */
@Component({
  selector: 'wn-activity-page',
  imports: [RouterLink, PageHeader, StatCard, Notice, BarChart, ProgressRing, Icon, FrNumberPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './activity-page.html',
  styleUrl: './activity-page.scss',
})
export class ActivityPage {
  private readonly facade = inject(ActivityDashboardFacade);
  private readonly destroyRef = inject(DestroyRef);

  /** ?ajout=<nom> apres l'enregistrement d'une activite (liaison automatique des query params). */
  readonly ajout = input<string>();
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
  protected readonly openIdea = signal<number | null>(null);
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
          this.state.set(data.failedParts.length === 6 ? { status: 'error' } : { status: 'ready', data }),
        error: () => this.state.set({ status: 'error' }),
      });
  }

  protected toggleIdea(id: number): void {
    this.openIdea.update((current) => (current === id ? null : id));
  }
}
