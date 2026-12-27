import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, concatMap, forkJoin, from, map, of, switchMap, toArray } from 'rxjs';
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
  /**
   * Type de compte declare a l'inscription quand ce n'est pas « retraité(e) » : la personne a recu le role
   * par defaut et attend que l'administrateur lui donne le bon role dans Keycloak.
   */
  declared: { kind: DeclaredKind; label: string; detail: string | null; followedEmail: string | null } | null;
}

export type DeclaredKind = 'AIDANT' | 'PROFESSIONNEL';

/** Roles qui donnent RETIREE : en direct, ou par le role par defaut donne a l'inscription. */
const RETIREE_ROLES = ['RETIREE', 'default-roles-wellnest'];
/** Un compte qui a l'un de ces roles n'est plus un(e) retraite(e) suivi(e) (role donne par l'administrateur). */
const SUPPORT_ROLES = ['CAREGIVER', 'SPECIALIST', 'ADMIN'];

/** Choix « Je suis… » du formulaire d'inscription (attribut accountType du realm). */
/** Le professionnel ne donne pas de numero : il ne pourrait pas etre verifie. L'administrateur le valide en connaissance de cause. */
const DECLARED: Record<DeclaredKind, { label: string; detailAttribute?: string; detailLabel?: string }> = {
  AIDANT: { label: 'proche aidant(e)', detailAttribute: 'followedEmail', detailLabel: 'accompagne' },
  PROFESSIONNEL: { label: 'professionnel(le) de santé' },
};

interface KeycloakUser {
  id: string;
  username: string;
  firstName?: string;
  lastName?: string;
  email?: string;
  enabled?: boolean;
  createdTimestamp?: number;
  attributes?: Record<string, string[]>;
}

interface KeycloakRole {
  id: string;
  name: string;
}

/**
 * Liste des retraite(e)s : Keycloak est l'annuaire des comptes de la plateforme.
 * GET /admin/realms/wellnest/roles/{role}/users ne renvoie que les comptes qui ont le role EN DIRECT.
 * Or un compte cree par l'inscription recoit RETIREE a travers le role par defaut « default-roles-wellnest ».
 * On reunit donc les deux listes, puis on retire les comptes passes aidant, professionnel ou administrateur.
 * API d'administration du realm, autorisee par les roles
 * view-realm, view-users et query-users du client realm-management donnes au compte administrateur (realm-wellnest.json).
 * L'appel ne passe pas par /api : le jeton est ajoute ici.
 */
@Injectable({ providedIn: 'root' })
export class AdminDataService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly kc = inject(APP_CONFIG).keycloak;

  /**
   * Valide une demande faite a l'inscription : donne le role CAREGIVER ou SPECIALIST, retire le role de retraite(e)
   * (sinon la personne verrait ses propres donnees) et la lie a la personne qu'elle accompagne (attribut followedUserId).
   * Demande le role manage-users du client realm-management (realm-wellnest.json).
   */
  validate(account: SeniorAccount, kind: DeclaredKind, followedUserId: string): Observable<void> {
    const realm = `${this.kc.url}/admin/realms/${this.kc.realm}`;
    const user = `${realm}/users/${account.id}`;
    return from(this.auth.token()).pipe(
      switchMap((token) => {
        const headers: Record<string, string> = token ? { Authorization: `Bearer ${token}` } : {};
        const role = kind === 'AIDANT' ? 'CAREGIVER' : 'SPECIALIST';
        return forkJoin({
          target: this.http.get<KeycloakRole>(`${realm}/roles/${role}`, { headers }),
          current: this.http.get<KeycloakRole[]>(`${user}/role-mappings/realm`, { headers }),
          profile: this.http.get<KeycloakUser>(user, { headers }),
        }).pipe(
          switchMap(({ target, current, profile }) => {
            const retiree = current.filter((r) => RETIREE_ROLES.includes(r.name));
            const steps: Observable<unknown>[] = [
              this.http.post(`${user}/role-mappings/realm`, [target], { headers }),
              retiree.length ? this.http.delete(`${user}/role-mappings/realm`, { headers, body: retiree }) : of(null),
              this.http.put(user, { ...profile, attributes: { ...profile.attributes, followedUserId: [followedUserId] } }, { headers }),
            ];
            // Une etape apres l'autre : le role d'abord, pour ne jamais laisser un compte sans role.
            return from(steps).pipe(concatMap((step) => step), toArray());
          }),
        );
      }),
      map(() => undefined),
    );
  }

  seniors(): Observable<SeniorAccount[]> {
    return from(this.auth.token()).pipe(
      switchMap((token) => {
        const members = (role: string) =>
          this.http.get<KeycloakUser[]>(`${this.kc.url}/admin/realms/${this.kc.realm}/roles/${role}/users`, {
            // briefRepresentation=false : les attributs (type de compte declare) sont renvoyes.
            params: { first: 0, max: 500, briefRepresentation: false },
            headers: token ? { Authorization: `Bearer ${token}` } : {},
          });
        return forkJoin(
          [...RETIREE_ROLES, ...SUPPORT_ROLES].map((role) => members(role)),
        );
      }),
      map((lists) => {
        const support = new Set(lists.slice(RETIREE_ROLES.length).flat().map((u) => u.id));
        const retirees = new Map(lists.slice(0, RETIREE_ROLES.length).flat().map((u) => [u.id, u]));
        return toSeniors([...retirees.values()].filter((u) => !support.has(u.id)));
      }),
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
      declared: declaredOf(u.attributes),
    }))
    .sort((a, b) => a.name.localeCompare(b.name, 'fr'));
}

function declaredOf(attributes: Record<string, string[]> = {}): SeniorAccount['declared'] {
  const type = attributes['accountType']?.[0] as DeclaredKind | undefined;
  const kind = type && DECLARED[type];
  if (!kind) return null;
  const value = kind.detailAttribute ? attributes[kind.detailAttribute]?.[0]?.trim() : undefined;
  return {
    kind: type,
    label: kind.label,
    detail: value ? `${kind.detailLabel} ${value}` : null,
    followedEmail: type === 'AIDANT' && value ? value.toLowerCase() : null,
  };
}
