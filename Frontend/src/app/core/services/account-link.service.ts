import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { APP_CONFIG } from '../config/app-config';

/**
 * Un proche aidant ou un professionnel valide par l'administrateur relie son compte au contact
 * que la personne retraitee a cree pour lui (MS5 : POST /api/contacts/link-my-account).
 * Sans ce lien, « Mes proches » affiche « Pas de compte WellNest » et rien ne peut etre partage.
 * Appele une fois a l'ouverture de l'application ; MS5 ne change rien si c'est deja fait.
 */
@Injectable({ providedIn: 'root' })
export class AccountLinkService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly url = `${inject(APP_CONFIG).apiBaseUrl}/api/contacts/link-my-account`;
  private done = false;

  linkOnce(): void {
    if (this.done || !this.auth.followedUserId()) return;
    this.done = true;
    // Echec silencieux : MS5 pas encore a jour, arrete, ou proche pas encore ajoute par la personne retraitee.
    this.http.post(this.url, null).subscribe({ error: () => undefined });
  }
}
