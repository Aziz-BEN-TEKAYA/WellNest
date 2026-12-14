import { Injectable, inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';

/**
 * Utilisateur connecte, lu dans le token Keycloak (ou utilisateur de demonstration si Keycloak
 * est coupe). Les fonctionnalites appellent toujours userId() et firstName() : rien a changer chez elles.
 * userId() = "sub" du token = le userId enregistre dans nos microservices.
 */
@Injectable({ providedIn: 'root' })
export class CurrentUserService {
  private readonly auth = inject(AuthService);

  userId(): string {
    return this.auth.userId();
  }

  firstName(): string {
    return this.auth.firstName();
  }
}
