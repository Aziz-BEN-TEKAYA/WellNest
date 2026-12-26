import { Injectable, inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';

/**
 * Utilisateur connecte, lu dans le token Keycloak (ou utilisateur de demonstration si Keycloak
 * est coupe). Les fonctionnalites appellent toujours userId() et firstName() : rien a changer chez elles.
 *
 * userId() = le senior dont on affiche les donnees (= le userId enregistre dans nos microservices) :
 * - un senior voit ses propres donnees (son "sub") ;
 * - un aidant ou un specialiste voit celles du senior qu'il suit (claim "followed_user_id").
 *   Les microservices l'autorisent grace a son role CAREGIVER ou SPECIALIST ;
 * - l'administrateur voit, en lecture seule, le senior choisi dans la page Administration.
 * firstName() reste le prenom de la personne connectee (salutation).
 */
@Injectable({ providedIn: 'root' })
export class CurrentUserService {
  private readonly auth = inject(AuthService);

  userId(): string {
    return this.auth.dataUserId();
  }

  firstName(): string {
    return this.auth.firstName();
  }

  /** Vrai quand la personne connectee consulte les donnees d'un autre senior (suivi, ou choisi par l'admin). */
  viewsFollowedSenior(): boolean {
    return this.auth.followedUserId() !== null || this.auth.readOnly();
  }

  /** Vrai quand l'administrateur consulte un senior : rien ne peut etre modifie. */
  readOnly(): boolean {
    return this.auth.readOnly();
  }
}
