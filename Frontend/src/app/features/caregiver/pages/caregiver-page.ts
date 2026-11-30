import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { DateBadge, Icon, Notice, PageHeader } from '../../../shared/ui';
import { CaregiverDataService } from '../data-access/caregiver.data';

/** Maquettes 10 et 11 : « Mes proches » (contacts, invitation, visites, autorisations de partage). */
@Component({
  selector: 'wn-caregiver-page',
  imports: [PageHeader, Notice, DateBadge, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './caregiver-page.html',
  styleUrl: './caregiver-page.scss',
})
export class CaregiverPage {
  protected readonly data = toSignal(inject(CaregiverDataService).load());
  /** Reponse a l'invitation (locale tant que le service n'est pas branche) */
  protected readonly invitationAnswer = signal<'yes' | 'no' | null>(null);
  protected readonly pendingMessage = signal<string | null>(null);

  protected notConnected(action: string): void {
    this.pendingMessage.set(`« ${action} » sera disponible quand le service Mes proches sera branché.`);
  }
}
