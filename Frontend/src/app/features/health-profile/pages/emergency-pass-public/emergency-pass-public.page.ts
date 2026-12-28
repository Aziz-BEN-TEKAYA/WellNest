import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { EmergencyPass } from '../../data-access/emergency-pass.model';
import { EmergencyPassService } from '../../data-access/emergency-pass.service';

@Component({
  selector: 'app-emergency-pass-public-page',
  standalone: true,
  imports: [CommonModule],
  template: `
    <section class="pass-page">
      <h1>Passeport d'urgence</h1>

      @if (loading()) {
        <p>Chargement...</p>
      } @else if (error()) {
        <p class="error">{{ error() }}</p>
      } @else if (pass(); as p) {
        <div class="card">
          <p><strong>Groupe sanguin :</strong> {{ p.bloodType || 'Non renseigné' }}</p>
          <p><strong>Allergies :</strong> {{ p.allergies || 'Aucune' }}</p>
          <p><strong>Traitements :</strong> {{ p.treatments || 'Aucun' }}</p>
          <p>
            <strong>Contact d'urgence :</strong>
            {{ p.emergencyContactName || 'Non renseigné' }}
            @if (p.emergencyContactPhone) {
              — <a [href]="'tel:' + p.emergencyContactPhone">{{ p.emergencyContactPhone }}</a>
            }
          </p>
        </div>
      }
    </section>
  `,
  styles: [`
    .pass-page {
      max-width: 600px;
      margin: 2rem auto;
      padding: 1.5rem;
      font-family: system-ui, sans-serif;
    }
    .card {
      border: 1px solid #d1d5db;
      border-radius: 12px;
      padding: 1.25rem;
      background: #fff;
    }
    .error {
      color: #b91c1c;
      font-weight: 600;
    }
  `]
})
export class EmergencyPassPublicPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly service = inject(EmergencyPassService);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly pass = signal<EmergencyPass | null>(null);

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
      }
    });
  }
}
