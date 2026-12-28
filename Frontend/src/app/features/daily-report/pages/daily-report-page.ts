import { ChangeDetectionStrategy, Component, DestroyRef, OnDestroy, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { SpeechService } from '../../../core/services/speech.service';
import { Icon, Notice, PageHeader, SimulatedBadge, ViewerTextPipe } from '../../../shared/ui';
import { fullDate } from '../../../shared/utils/dates';
import { DailyReport, DailyReportDataService, Insights, calendar } from '../data-access/daily-report.data';
import { HabitChart } from '../ui/habit-chart';

type State =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'empty' }
  | { status: 'ready'; report: DailyReport };

/**
 * Maquette 14 : « Mon rapport du jour » (genere par l'AI Engine), avec ce que l'IA a calcule :
 * courbes et prevision (regression lineaire), journees inhabituelles (Isolation Forest),
 * profil et comparaison a des personnes au rythme proche (K-Means).
 */
@Component({
  selector: 'wn-daily-report-page',
  imports: [PageHeader, SimulatedBadge, Notice, Icon, HabitChart, ViewerTextPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './daily-report-page.html',
  styleUrl: './daily-report-page.scss',
})
export class DailyReportPage implements OnDestroy {
  private readonly data = inject(DailyReportDataService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly speech = inject(SpeechService);

  protected readonly state = signal<State>({ status: 'loading' });
  protected readonly report = computed(() => {
    const state = this.state();
    return state.status === 'ready' ? state.report : null;
  });
  protected readonly insights = signal<Insights | null>(null);
  protected readonly selectedMetric = signal<string | null>(null);
  protected readonly selectedDay = signal<string | null>(null);

  protected readonly curve = computed(() => {
    const curves = this.insights()?.curves ?? [];
    return curves.find((c) => c.metric === this.selectedMetric()) ?? curves[0] ?? null;
  });
  protected readonly unusualDates = computed(() => (this.insights()?.unusualDays ?? []).map((u) => u.date));
  protected readonly days = computed(() => calendar(this.insights()?.unusualDays ?? [], new Date()));
  protected readonly unusualCount = computed(() => this.days().filter((d) => d.unusual).length);
  protected readonly dayDetail = computed(() => this.days().find((d) => d.date === this.selectedDay()) ?? null);
  /** Echelle commune a chaque paire « vous / votre groupe » : la plus grande des deux valeurs fait toute la ligne. */
  protected readonly peers = computed(() =>
    (this.insights()?.profile?.peers ?? []).map((p) => {
      const max = Math.max(p.mine, p.group, 1e-6);
      return { ...p, minePct: (p.mine / max) * 100, groupPct: (p.group / max) * 100 };
    }),
  );

  protected readonly date = capitalize(fullDate(new Date()));
  private readonly user = inject(CurrentUserService);
  /** Un proche, un professionnel ou l'admin lit le rapport d'un(e) retraité(e) : le « vous » du rapport désigne cette personne. */
  protected readonly intro = this.user.viewsFollowedSenior()
    ? `Bonjour ${this.user.firstName()}. Voici, en quelques mots, comment se sont passés les derniers jours de la personne que vous accompagnez, par rapport à ses habitudes. Dans ce rapport, « vous » désigne cette personne.`
    : `Bonjour ${this.user.firstName()}. Voici, en quelques mots, comment se sont passés vos derniers jours par rapport à vos habitudes.`;

  constructor() {
    this.reload();
  }

  /** « Ecouter » : lit tout le rapport a voix haute (FT3). Un second clic arrete la lecture. */
  protected listen(r: DailyReport): void {
    if (this.speech.speaking()) {
      this.speech.stop();
      return;
    }
    const parts = [this.intro, r.summary];
    if (r.goingWell.length) parts.push('Ce qui va bien.', ...r.goingWell);
    if (r.toWatch.length) parts.push('À surveiller doucement.', ...r.toWatch);
    if (r.ideas.length) parts.push("Nos idées pour aujourd'hui.", ...r.ideas);
    parts.push(r.limitsNote);
    this.speech.speak(parts.join(' '));
  }

  /** « Imprimer » : impression du navigateur ; le menu et les boutons sont masques (styles @media print). */
  protected print(): void {
    this.speech.stop();
    window.print();
  }

  protected capitalizeLabel(text: string): string {
    return capitalize(text);
  }

  protected toggleDay(date: string): void {
    this.selectedDay.set(this.selectedDay() === date ? null : date);
  }

  ngOnDestroy(): void {
    this.speech.stop();
  }

  protected reload(): void {
    this.state.set({ status: 'loading' });
    this.data
      .load()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (report) => this.state.set(report ? { status: 'ready', report } : { status: 'empty' }),
        error: () => this.state.set({ status: 'error' }),
      });
    this.data
      .insights()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((i) => this.insights.set(i));
  }
}

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}
