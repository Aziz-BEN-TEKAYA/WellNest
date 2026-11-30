import { Injectable, inject } from '@angular/core';
import { APP_CONFIG } from '../config/app-config';

/**
 * Utilisateur connecte. Pour l'instant : utilisateur de demonstration (APP_CONFIG).
 * Avec Keycloak, seule cette classe changera (lecture du jeton) : les fonctionnalites
 * continueront d'appeler userId() et firstName().
 */
@Injectable({ providedIn: 'root' })
export class CurrentUserService {
  private readonly config = inject(APP_CONFIG);

  userId(): number {
    return this.config.demoUser.id;
  }

  firstName(): string {
    return this.config.demoUser.firstName;
  }
}
