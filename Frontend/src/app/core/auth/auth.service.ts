import { Injectable, computed, inject, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { APP_CONFIG } from '../config/app-config';

/** Roles du realm Keycloak "wellnest" (memes noms que dans les microservices). */
export type WellNestRole = 'RETIREE' | 'CAREGIVER' | 'SPECIALIST' | 'ADMIN';

const WELLNEST_ROLES: readonly WellNestRole[] = ['RETIREE', 'CAREGIVER', 'SPECIALIST', 'ADMIN'];

/** Senior consulte par l'administrateur. */
export interface ViewedSenior {
  id: string;
  name: string;
}

const VIEWED_KEY = 'wellnest.viewedSenior';

function readViewedSenior(): ViewedSenior | null {
  try {
    const raw = sessionStorage.getItem(VIEWED_KEY);
    const value = raw ? (JSON.parse(raw) as ViewedSenior) : null;
    return value?.id ? value : null;
  } catch {
    return null;
  }
}

/** Etat de la connexion : connecte via Keycloak, ou mode demonstration (Keycloak coupe ou injoignable). */
export type AuthMode = 'keycloak' | 'demo';

/**
 * Connexion Keycloak (Authorization Code + PKCE, client public "wellnest-frontend").
 *
 * Au demarrage de l'application (provideAppInitializer dans app.config.ts) :
 * - si l'utilisateur n'est pas connecte, il est redirige vers la page de connexion WellNest ;
 * - au retour, le token est gere ici (renouvele automatiquement avant expiration).
 *
 * Si Keycloak est desactive (APP_CONFIG.keycloak.enabled=false) ou injoignable, l'application
 * passe en mode demonstration avec l'utilisateur APP_CONFIG.demoUser : personne n'est bloque
 * pendant le developpement. La securite reelle est faite cote Gateway et microservices.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly config = inject(APP_CONFIG);
  private keycloak?: Keycloak;

  private readonly _mode = signal<AuthMode>('demo');
  private readonly _profile = signal<{
    id: string;
    firstName: string;
    fullName: string;
    roles: WellNestRole[];
    followedUserId: string | null;
  }>({
    id: this.config.demoUser.id,
    firstName: this.config.demoUser.firstName,
    fullName: this.config.demoUser.firstName,
    roles: ['RETIREE'],
    followedUserId: null,
  });

  readonly mode = this._mode.asReadonly();
  readonly isLoggedIn = computed(() => this._mode() === 'keycloak');
  /** "sub" de la personne connectee. */
  readonly userId = computed(() => this._profile().id);
  /**
   * Senior suivi par un aidant ou un specialiste (claim "followed_user_id", attribut Keycloak
   * followedUserId que seul l'admin peut modifier), sinon null.
   */
  readonly followedUserId = computed(() => {
    const p = this._profile();
    const supports = p.roles.includes('CAREGIVER') || p.roles.includes('SPECIALIST');
    return supports && !p.roles.includes('RETIREE') ? p.followedUserId : null;
  });
  /**
   * Senior choisi par l'administrateur dans la page Administration (garde pour l'onglet, sessionStorage).
   * Ignore pour tout autre role.
   */
  private readonly _viewedSenior = signal<ViewedSenior | null>(readViewedSenior());
  readonly viewedSenior = computed(() => (this.hasRole('ADMIN') ? this._viewedSenior() : null));
  /** Vrai quand l'administrateur consulte un senior : l'application est alors en lecture seule. */
  readonly readOnly = computed(() => this.viewedSenior() !== null);
  /** Senior dont l'application affiche les donnees : le senior suivi ou consulte, ou la personne connectee. */
  readonly dataUserId = computed(() => this.followedUserId() ?? this.viewedSenior()?.id ?? this.userId());
  readonly firstName = computed(() => this._profile().firstName);
  readonly fullName = computed(() => this._profile().fullName);
  readonly roles = computed(() => this._profile().roles);

  /** Appele une seule fois, avant l'affichage de l'application. */
  async init(): Promise<void> {
    // Passeport d'urgence (lien du QR code) : page publique, aucune connexion demandee
    if (location.pathname.startsWith('/emergency-pass/')) {
      return;
    }
    const kc = this.config.keycloak;
    if (!kc.enabled) {
      console.info('[WellNest] Keycloak desactive : mode demonstration.');
      return;
    }
    if (!(await this.isReachable(`${kc.url}/realms/${kc.realm}`))) {
      console.warn(`[WellNest] Keycloak injoignable (${kc.url}) : mode demonstration. `
        + 'Lancer infra\\local\\start-keycloak.cmd pour activer la connexion.');
      return;
    }

    this.keycloak = new Keycloak({ url: kc.url, realm: kc.realm, clientId: kc.clientId });
    this.keycloak.onTokenExpired = () => void this.keycloak?.updateToken(30).catch(() => this.login());

    const authenticated = await this.keycloak.init({
      onLoad: 'login-required',
      pkceMethod: 'S256',
      checkLoginIframe: false,
    });
    if (authenticated) {
      this.readProfile();
      this._mode.set('keycloak');
    }
  }

  /** Token a jour (renouvele s'il expire dans moins de 30 s), ou null en mode demonstration. */
  async token(): Promise<string | null> {
    if (!this.keycloak?.authenticated) {
      return null;
    }
    try {
      await this.keycloak.updateToken(30);
      return this.keycloak.token ?? null;
    } catch {
      await this.login();
      return null;
    }
  }

  hasRole(...roles: WellNestRole[]): boolean {
    return roles.some((role) => this.roles().includes(role));
  }

  /** Administration : consulter un senior (lecture seule), ou null pour revenir a la liste. */
  viewSenior(senior: ViewedSenior | null): void {
    this._viewedSenior.set(senior);
    try {
      if (senior) sessionStorage.setItem(VIEWED_KEY, JSON.stringify(senior));
      else sessionStorage.removeItem(VIEWED_KEY);
    } catch {
      /* stockage indisponible : le choix vaut pour la page ouverte */
    }
  }

  login(): Promise<void> {
    return this.keycloak ? this.keycloak.login() : Promise.resolve();
  }

  /** Deconnexion Keycloak (session SSO comprise), puis retour sur la page de connexion. */
  logout(): Promise<void> {
    this.viewSenior(null);
    return this.keycloak ? this.keycloak.logout({ redirectUri: window.location.origin }) : Promise.resolve();
  }

  /** Ouvre la page "Mon compte" de Keycloak (mot de passe, informations personnelles). */
  accountUrl(): string | null {
    return this.keycloak ? this.keycloak.createAccountUrl() : null;
  }

  private readProfile(): void {
    const token = this.keycloak?.tokenParsed as
      | {
          sub?: string;
          given_name?: string;
          name?: string;
          preferred_username?: string;
          realm_access?: { roles?: string[] };
          followed_user_id?: string;
        }
      | undefined;
    if (!token?.sub) {
      return;
    }
    const roles = (token.realm_access?.roles ?? []).filter((r): r is WellNestRole =>
      (WELLNEST_ROLES as readonly string[]).includes(r));
    this._profile.set({
      id: token.sub,
      firstName: token.given_name ?? token.preferred_username ?? '',
      fullName: token.name ?? token.preferred_username ?? '',
      roles,
      followedUserId: token.followed_user_id || null,
    });
  }

  private async isReachable(url: string): Promise<boolean> {
    try {
      const response = await fetch(url, { signal: AbortSignal.timeout(2500) });
      return response.ok;
    } catch {
      return false;
    }
  }
}
