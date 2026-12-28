import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { EmergencyPassPublic } from '../../data-access/emergency-pass.model';
import { EmergencyPassService } from '../../data-access/emergency-pass.service';

/** Page ouverte par le QR code : publique (aucune connexion), seulement les informations utiles aux secours. */
@Component({
  selector: 'wn-emergency-pass-public-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="pass-page">
      <h1>Passeport d'urgence</h1>
      @if (loading()) {
        <p>Chargement…</p>
      } @else if (error()) {
        <p class="error" role="alert">{{ error() }}</p>
      } @else if (pass(); as p) {
        <dl class="card">
          <dt>Groupe sanguin</dt><dd>{{ p.bloodType || 'Non renseigné' }}</dd>
          <dt>Allergies</dt><dd>{{ p.allergies || 'Aucune déclarée' }}</dd>
          <dt>Traitements</dt><dd>{{ p.treatments || 'Aucun déclaré' }}</dd>
          <dt>Personne à prévenir</dt>
          <dd>
            {{ p.emergencyContactName || 'Non renseignée' }}
            @if (p.emergencyContactPhone) {
              — <a [href]="'tel:' + p.emergencyContactPhone">{{ p.emergencyContactPhone }}</a>
            }
          </dd>
        </dl>
        <p class="note">Informations déclarées sur WellNest par la personne elle-même.</p>
      }
    </main>
  `,
  styles: `
    .pass-page { max-width: 36rem; margin: 2rem auto; padding: 0 1rem; font-size: 1.1rem; }
    h1 { font-size: 1.6rem; }
    .card { margin: 0; padding: 1.2rem; border: 1.5px solid var(--wn-border-strong, #94a3b8); border-radius: .8rem; }
    dt { font-weight: 800; margin-top: .8rem; }
    dt:first-child { margin-top: 0; }
    dd { margin: .2rem 0 0; }
    a { font-weight: 800; }
    .error { font-weight: 700; }
    .note { font-size: .9rem; opacity: .75; }
  `,
})
export class EmergencyPassPublicPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly service = inject(EmergencyPassService);

  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly pass = signal<EmergencyPassPublic | null>(null);

  ngOnInit(): void {
    const token = this.route.snapshot.paramMap.get('token');
    if (!token) {
      this.error.set('Lien invalide.');
      this.loading.set(false);
      return;
    }
    this.service.getPublicByToken(token).subscribe({
      next: (data) => {
        this.pass.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.error.set("Ce passeport d'urgence est introuvable, désactivé ou expiré.");
        this.loading.set(false);
      },
    });
  }
}
