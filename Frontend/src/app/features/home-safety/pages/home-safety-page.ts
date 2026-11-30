import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Icon, Notice, PageHeader, SimulatedBadge, StatCard, StatusChip } from '../../../shared/ui';
import { HomeSafetyDataService } from '../data-access/home-safety.data';

/** Maquettes 12 et 13 : « Ma maison » (pieces, equipements, historique). */
@Component({
  selector: 'wn-home-safety-page',
  imports: [PageHeader, StatCard, StatusChip, Notice, SimulatedBadge, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './home-safety-page.html',
  styleUrl: './home-safety-page.scss',
})
export class HomeSafetyPage {
  protected readonly data = toSignal(inject(HomeSafetyDataService).load());
  protected readonly alertDone = signal(false);
  protected readonly pendingMessage = signal<string | null>(null);

  protected notConnected(action: string): void {
    this.pendingMessage.set(`« ${action} » sera disponible quand le service Ma maison sera branché.`);
  }
}
