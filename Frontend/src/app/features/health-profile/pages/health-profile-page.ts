import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import * as QRCode from 'qrcode';
import { DateBadge, Icon, Notice, PageHeader, SimulatedBadge, StatCard, StatusChip } from '../../../shared/ui';
import { EmergencyPass } from '../data-access/emergency-pass.model';
import { EmergencyPassService } from '../data-access/emergency-pass.service';
import { HealthProfileDataService } from '../data-access/health-profile.data';

/** Maquettes 02 et 03 : « Ma sante » (mesures, tension sur 7 jours, rendez-vous, dossier). */
@Component({
  selector: 'wn-health-profile-page',
  imports: [
    FormsModule,
    PageHeader,
    StatCard,
    StatusChip,
    Notice,
    SimulatedBadge,
    DateBadge,
    Icon,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './health-profile-page.html',
  styleUrl: './health-profile-page.scss',
})
export class HealthProfilePage implements OnInit {
  private readonly dataService = inject(HealthProfileDataService);
  private readonly emergencyPassService = inject(EmergencyPassService);

  private readonly profileId = 1;

  protected readonly profile = toSignal(this.dataService.load());
  protected readonly weather = toSignal(this.dataService.loadWeather(1));
  protected readonly pendingMessage = signal<string | null>(null);

  protected readonly passStatusMessage = signal<string | null>(null);
  protected readonly passError = signal<string | null>(null);
  protected readonly savingPass = signal(false);
  protected readonly rotatingToken = signal(false);
  protected readonly copiedLink = signal(false);
  protected readonly qrCodeDataUrl = signal<string | null>(null);

  protected emergencyPass: EmergencyPass = {
    profileId: this.profileId,
    bloodType: '',
    allergies: '',
    treatments: '',
    emergencyContactName: '',
    emergencyContactPhone: '',
    active: true,
    expiresAt: null,
  };

  ngOnInit(): void {
    this.emergencyPassService.getByProfile(this.profileId).subscribe({
      next: (pass) => {
        this.emergencyPass = {
          ...pass,
          bloodType: pass.bloodType ?? '',
          allergies: pass.allergies ?? '',
          treatments: pass.treatments ?? '',
          emergencyContactName: pass.emergencyContactName ?? '',
          emergencyContactPhone: pass.emergencyContactPhone ?? '',
        };
        void this.updateQrCode();
      },
      error: (err) => {
        if (err?.status !== 404) {
          this.passError.set('Impossible de charger le passeport d’urgence.');
        }
      },
    });
  }

  protected get shareUrl(): string | null {
    const token = this.emergencyPass.shareToken;
    if (!token || typeof window === 'undefined') {
      return null;
    }
    return `${window.location.origin}/emergency-pass/${token}`;
  }

  protected get shortShareLabel(): string {
    const token = this.emergencyPass.shareToken;
    if (!token) {
      return '';
    }
    return `wellnest / emergency-pass / ${token.slice(0, 6)}…${token.slice(-4)}`;
  }

  protected saveEmergencyPass(): void {
    this.savingPass.set(true);
    this.passError.set(null);
    this.passStatusMessage.set(null);

    const payload: EmergencyPass = {
      ...this.emergencyPass,
      profileId: this.profileId,
      bloodType: this.emergencyPass.bloodType?.trim() || null,
      allergies: this.emergencyPass.allergies?.trim() || null,
      treatments: this.emergencyPass.treatments?.trim() || null,
      emergencyContactName: this.emergencyPass.emergencyContactName?.trim() || null,
      emergencyContactPhone: this.emergencyPass.emergencyContactPhone?.trim() || null,
    };

    this.emergencyPassService.upsertByProfile(this.profileId, payload).subscribe({
      next: (saved) => {
        this.emergencyPass = { ...saved };
        this.savingPass.set(false);
        this.passStatusMessage.set('Passeport d’urgence enregistré.');
        void this.updateQrCode();
      },
      error: () => {
        this.savingPass.set(false);
        this.passError.set('Échec de l’enregistrement du passeport d’urgence.');
      },
    });
  }

  protected rotateEmergencyToken(): void {
    this.rotatingToken.set(true);
    this.passError.set(null);
    this.passStatusMessage.set(null);
    this.copiedLink.set(false);

    this.emergencyPassService.rotateToken(this.profileId).subscribe({
      next: (updated) => {
        this.emergencyPass = { ...updated };
        this.rotatingToken.set(false);
        this.passStatusMessage.set('Nouveau lien généré. L’ancien lien est désormais invalide.');
        void this.updateQrCode();
      },
      error: () => {
        this.rotatingToken.set(false);
        this.passError.set('Impossible de régénérer le lien (enregistre d’abord le passeport).');
      },
    });
  }

  protected async copyShareLink(): Promise<void> {
    const url = this.shareUrl;
    if (!url) {
      return;
    }
    try {
      await navigator.clipboard.writeText(url);
      this.copiedLink.set(true);
      setTimeout(() => this.copiedLink.set(false), 2500);
    } catch {
      this.passError.set('Copie automatique impossible, copie le lien manuellement.');
    }
  }

  protected downloadQrCode(): void {
    const dataUrl = this.qrCodeDataUrl();
    if (!dataUrl) {
      return;
    }
    const link = document.createElement('a');
    link.href = dataUrl;
    link.download = 'wellnest-passeport-urgence.png';
    link.click();
  }

  protected async sharePass(): Promise<void> {
    const url = this.shareUrl;
    if (!url) {
      return;
    }
    if (navigator.share) {
      try {
        await navigator.share({
          title: 'Passeport d’urgence WellNest',
          text: 'Fiche d’urgence médicale sécurisée',
          url,
        });
        return;
      } catch {
        // L'utilisateur a annulé le partage
      }
    }
    await this.copyShareLink();
  }

  protected notConnected(action: string): void {
    this.pendingMessage.set(`« ${action} » sera disponible quand le service Ma santé sera branché.`);
  }

  private async updateQrCode(): Promise<void> {
    const url = this.shareUrl;
    if (!url) {
      this.qrCodeDataUrl.set(null);
      return;
    }
    try {
      const dataUrl = await QRCode.toDataURL(url, {
        width: 180,
        margin: 1,
      });
      this.qrCodeDataUrl.set(dataUrl);
    } catch {
      this.qrCodeDataUrl.set(null);
    }
  }
}
