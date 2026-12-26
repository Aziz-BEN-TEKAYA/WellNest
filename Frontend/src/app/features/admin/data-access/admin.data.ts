import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, from, map, switchMap } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { APP_CONFIG } from '../../../core/config/app-config';

/** Senior inscrit sur WellNest (compte Keycloak avec le role RETIREE). */
export interface SeniorAccount {
  id: string;
  name: string;
  username: string;
  email: string | null;
  enabled: boolean;
  since: string | null;
}

interface KeycloakUser {
  id: string;
  username: string;
  firstName?: string;
  lastName?: string;
  email?: string;
  enabled?: boolean;
  createdTimestamp?: number;
}

/**
 * Liste des seniors : Keycloak est l'annuaire des comptes de la plateforme.
 * API d'administration du realm (GET /admin/realms/wellnest/roles/RETIREE/users), autorisee par les roles
 * view-realm, view-users et query-users du client realm-management donnes au compte administrateur (realm-wellnest.json).
 * L'appel ne passe pas par /api : le jeton est ajoute ici.
 */
@Injectable({ providedIn: 'root' })
export class AdminDataService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly kc = inject(APP_CONFIG).keycloak;

  seniors(): Observable<SeniorAccount[]> {
    const url = `${this.kc.url}/admin/realms/${this.kc.realm}/roles/RETIREE/users`;
    return from(this.auth.token()).pipe(
      switchMap((token) =>
        this.http.get<KeycloakUser[]>(url, {
          params: { first: 0, max: 200 },
          headers: token ? { Authorization: `Bearer ${token}` } : {},
        }),
      ),
      map(toSeniors),
    );
  }
}

export function toSeniors(users: KeycloakUser[]): SeniorAccount[] {
  return users
    .map((u) => ({
      id: u.id,
      name: [u.firstName, u.lastName].filter(Boolean).join(' ') || u.username,
      username: u.username,
      email: u.email ?? null,
      enabled: u.enabled !== false,
      since: u.createdTimestamp
        ? new Date(u.createdTimestamp).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' })
        : null,
    }))
    .sort((a, b) => a.name.localeCompare(b.name, 'fr'));
}
