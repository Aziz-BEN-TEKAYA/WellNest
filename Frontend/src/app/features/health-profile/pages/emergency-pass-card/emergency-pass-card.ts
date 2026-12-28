import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import * as QRCode from 'qrcode';
import { Icon, Notice } from '../../../../shared/ui';
import { EmergencyPass, EmergencyPassInput } from '../../data-access/emergency-pass.model';
import { EmergencyPassService } from '../../data-access/emergency-pass.service';

/**
 * Passeport d'urgence : groupe sanguin, allergies, traitements et contact, partages par un QR code.
 * Le lien ouvre une page publique (sans connexion) qui ne montre que ces informations.
 */
@Component({
  selector: 'wn-emergency-pass-card',
  imports: [Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './emergency-pass-card.html',
  styleUrl: './emergency-pass-card.scss',
})
export class EmergencyPassCard {
  private readonly service = inject(EmergencyPassService);
  readonly profileId = input.required<number>();

  protected readonly pass = signal<EmergencyPass | null>(null);
  protected readonly qrCode = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly copied = signal(false);

  protected readonly shareUrl = computed(() => {
    const token = this.pass()?.shareToken;
    return token ? `${location.origin}/emergency-pass/${token}` : null;
  });

  constructor() {
    effect((onCleanup) => {
      const sub = this.service.getByProfile(this.profileId()).subscribe({
        next: (p) => this.show(p),
        error: (e: HttpErrorResponse) => {
          this.pass.set(null);
          if (e.status !== 404) this.error.set("Impossible de charger le passeport d'urgence.");
        },
      });
      onCleanup(() => sub.unsubscribe());
    });
  }

  protected save(form: HTMLFormElement): void {
    const value = (name: string) => (form.elements.namedItem(name) as HTMLInputElement).value.trim() || null;
    const payload: EmergencyPassInput = {
      bloodType: value('bloodType')?.toUpperCase() ?? null,
      allergies: value('allergies'),
      treatments: value('treatments'),
      emergencyContactName: value('contactName'),
      emergencyContactPhone: value('contactPhone'),
      active: (form.elements.namedItem('active') as HTMLInputElement).checked,
      expiresAt: null,
    };
    this.call(this.service.upsertByProfile(this.profileId(), payload), "Passeport d'urgence enregistré.");
  }

  protected rotate(): void {
    this.call(this.service.rotateToken(this.profileId()), "Nouveau lien créé : l'ancien QR code ne fonctionne plus.");
  }

  protected async copy(): Promise<void> {
    const url = this.shareUrl();
    if (!url) return;
    try {
      await navigator.clipboard.writeText(url);
      this.copied.set(true);
      setTimeout(() => this.copied.set(false), 2500);
    } catch {
      this.error.set('Copie impossible : sélectionnez le lien et copiez-le.');
    }
  }

  protected async share(): Promise<void> {
    const url = this.shareUrl();
    if (!url) return;
    if (navigator.share) {
      try {
        await navigator.share({ title: "Passeport d'urgence WellNest", url });
        return;
      } catch {
        // partage annule : on copie le lien a la place
      }
    }
    await this.copy();
  }

  private call(request: ReturnType<EmergencyPassService['rotateToken']>, done: string): void {
    this.busy.set(true);
    this.message.set(null);
    this.error.set(null);
    request.subscribe({
      next: (p) => {
        this.busy.set(false);
        this.message.set(done);
        this.show(p);
      },
      error: (e: HttpErrorResponse) => {
        this.busy.set(false);
        const fields = e.error?.errors as Record<string, string> | undefined;
        this.error.set(fields ? Object.values(fields).join(' ') : "L'enregistrement a échoué. Réessayez.");
      },
    });
  }

  private show(p: EmergencyPass): void {
    this.pass.set(p);
    const url = this.shareUrl();
    if (!url) {
      this.qrCode.set(null);
      return;
    }
    QRCode.toDataURL(url, { width: 180, margin: 1 })
      .then((data) => this.qrCode.set(data))
      .catch(() => this.qrCode.set(null));
  }
}
