import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { DateBadge, Icon, Notice, PageHeader, SimulatedBadge, StatCard, StatusChip } from '../../../shared/ui';
import { HealthProfileDataService } from '../data-access/health-profile.data';

/** Maquettes 02 et 03 : « Ma sante » (mesures, tension sur 7 jours, rendez-vous, dossier). */
@Component({
  selector: 'wn-health-profile-page',
  imports: [PageHeader, StatCard, StatusChip, Notice, SimulatedBadge, DateBadge, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './health-profile-page.html',
  styleUrl: './health-profile-page.scss',
})
export class HealthProfilePage {
  protected readonly profile = toSignal(inject(HealthProfileDataService).load());
  protected readonly pendingMessage = signal<string | null>(null);

  protected notConnected(action: string): void {
    this.pendingMessage.set(`« ${action} » sera disponible quand le service Ma santé sera branché.`);
  }
}
