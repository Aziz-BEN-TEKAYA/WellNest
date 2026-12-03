import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { BarChart, Icon, Notice, PageHeader, SimulatedBadge, StatCard } from '../../../shared/ui';
import { SleepWellnessDataService } from '../data-access/sleep-wellness.data';

/** Maquettes 08 et 09 : « Sommeil et humeur ». */
@Component({
  selector: 'wn-sleep-wellness-page',
  imports: [PageHeader, StatCard, BarChart, Notice, SimulatedBadge, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './sleep-wellness-page.html',
  styleUrl: './sleep-wellness-page.scss',
})
export class SleepWellnessPage {
  protected readonly data = toSignal(inject(SleepWellnessDataService).load());
  protected readonly mood = signal('GOOD');
  protected readonly stress = signal('CALM');
  protected readonly pendingMessage = signal<string | null>(null);

  protected readonly choiceSummary = computed(() => {
    const d = this.data();
    if (!d) return '';
    const mood = d.moods.find((m) => m.value === this.mood())?.label ?? '';
    const stress = d.stressLevels.find((s) => s.value === this.stress())?.label.toLowerCase() ?? '';
    return `${mood}, ${stress}`;
  });

  protected notConnected(action: string): void {
    this.pendingMessage.set(`« ${action} » sera disponible quand le service Sommeil et humeur sera branché.`);
  }
}
