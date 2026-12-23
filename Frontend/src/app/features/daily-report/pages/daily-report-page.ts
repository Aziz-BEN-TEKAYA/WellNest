import { ChangeDetectionStrategy, Component, DestroyRef, OnDestroy, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { SpeechService } from '../../../core/services/speech.service';
import { Icon, Notice, PageHeader, SimulatedBadge } from '../../../shared/ui';
import { fullDate } from '../../../shared/utils/dates';
import { DailyReport, DailyReportDataService } from '../data-access/daily-report.data';

type State =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'empty' }
  | { status: 'ready'; report: DailyReport };

/** Maquette 14 : « Mon rapport du jour » (genere par l'AI Engine). */
@Component({
  selector: 'wn-daily-report-page',
  imports: [PageHeader, SimulatedBadge, Notice, Icon],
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
  protected readonly date = capitalize(fullDate(new Date()));
  protected readonly intro = `Bonjour ${inject(CurrentUserService).firstName()}. Voici, en quelques mots, comment se sont passés vos derniers jours par rapport à vos habitudes.`;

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
  }
}

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}
