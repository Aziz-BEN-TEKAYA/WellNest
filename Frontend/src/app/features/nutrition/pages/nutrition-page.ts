import { ChangeDetectionStrategy, Component, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Icon, Notice, PageHeader, ProgressBar, SimulatedBadge } from '../../../shared/ui';
import { NutritionDataService } from '../data-access/nutrition.data';

/** Maquettes 06 et 07 : « Repas et eau » (verres d'eau, repas du jour, objectifs, preferences). */
@Component({
  selector: 'wn-nutrition-page',
  imports: [PageHeader, Notice, ProgressBar, SimulatedBadge, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './nutrition-page.html',
  styleUrl: './nutrition-page.scss',
})
export class NutritionPage {
  protected readonly day = toSignal(inject(NutritionDataService).load());
  protected readonly glasses = signal(0);
  protected readonly pendingMessage = signal<string | null>(null);
  protected readonly glassSlots = computed(() => Array.from({ length: this.day()?.glassesGoal ?? 8 }, (_, i) => i));

  constructor() {
    // Initialise le compteur local a partir des donnees chargees.
    effect(() => {
      const day = this.day();
      if (day) this.glasses.set(day.glassesDrunk);
    });
  }

  protected drink(): void {
    this.glasses.update((n) => n + 1);
  }

  protected undo(): void {
    this.glasses.update((n) => Math.max(0, n - 1));
  }

  protected notConnected(action: string): void {
    this.pendingMessage.set(`« ${action} » sera disponible quand le service Repas et eau sera branché.`);
  }
}
