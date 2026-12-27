import { ChangeDetectionStrategy, Component, computed, inject, output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { FEATURES } from '../navigation/feature-registry';
import { PreferencesService } from '../services/preferences.service';
import { AuthService } from '../auth/auth.service';
import { Icon } from '../../shared/ui';

/** Menu de navigation (maquette 00) : liens generes depuis le registre des fonctionnalites. */
@Component({
  selector: 'wn-sidebar',
  imports: [RouterLink, RouterLinkActive, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a class="brand" routerLink="/accueil" (click)="navigate.emit()">
      <span class="logo"><wn-icon name="leaf" /></span>
      WellNest
    </a>
    <nav aria-label="Menu principal">
      <ul>
        @for (feature of features(); track feature.path) {
          <li>
            <a
              [routerLink]="'/' + feature.path"
              routerLinkActive="active"
              ariaCurrentWhenActive="page"
              (click)="navigate.emit()"
            >
              <wn-icon [name]="feature.icon" /> {{ feature.label }}
            </a>
          </li>
        }
      </ul>
    </nav>
    <div class="actions">
      <section class="account" aria-label="Mon compte">
        @if (auth.isLoggedIn()) {
          <p class="who"><wn-icon name="users" /> <span><strong>{{ auth.fullName() }}</strong><small>{{ roleLabel() }}</small></span></p>
          @if (auth.followedUserId()) {
            <p class="follows" role="status">Vous consultez les données de la personne retraitée que vous accompagnez.</p>
          }
          @if (auth.viewedSenior(); as s) {
            <p class="follows" role="status">Lecture seule : {{ s.name }}.</p>
          }
          @if (auth.accountUrl(); as accountUrl) {
            <a class="wn-btn wn-btn--outline" [href]="accountUrl">Mon compte</a>
          }
          <button type="button" class="wn-btn wn-btn--outline" (click)="auth.logout()">Se déconnecter</button>
        } @else {
          <p class="who demo"><wn-icon name="info" /> <span><strong>Mode démonstration</strong><small>Keycloak non démarré</small></span></p>
        }
      </section>
      <button type="button" class="wn-btn wn-btn--outline" (click)="preferences.toggleTheme()">
        <wn-icon name="contrast" />
        {{ preferences.theme() === 'dark' ? 'Mode clair' : 'Mode sombre' }}
      </button>
      <a class="wn-btn wn-btn--outline" routerLink="/mes-proches" (click)="navigate.emit()">
        <wn-icon name="phone" /> Appeler un proche
      </a>
      <button type="button" class="wn-btn help">
        <wn-icon name="help" /> Besoin d'aide ?
      </button>
    </div>
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: 1.25rem; height: 100%; padding: 1.25rem .9rem; }
    .brand { display: flex; align-items: center; gap: .6rem; font-weight: 800; font-size: 1.05rem; color: var(--wn-text); text-decoration: none; padding: 0 .35rem; }
    .logo { display: grid; place-items: center; width: 2.2rem; height: 2.2rem; border-radius: .6rem; background: var(--wn-primary); color: var(--wn-on-primary); }
    ul { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: .35rem; }
    nav a {
      display: flex; align-items: center; gap: .75rem; min-height: 2.6rem; padding: .45rem .8rem;
      border-radius: .75rem; border: 1.5px solid transparent; color: var(--wn-text); text-decoration: none; font-size: .9rem;
    }
    nav a:hover { background: var(--wn-surface-alt); }
    nav a.active { background: var(--wn-primary-soft); border-color: var(--wn-primary); font-weight: 800; }
    .actions { margin-top: auto; display: flex; flex-direction: column; gap: .6rem; }
    .actions .wn-btn { width: 100%; font-size: .85rem; }
    .account { display: flex; flex-direction: column; gap: .5rem; padding-bottom: .6rem; border-bottom: 1px solid var(--wn-border); }
    .who { display: flex; align-items: center; gap: .55rem; margin: 0 .35rem; font-size: .9rem; }
    .who span { display: flex; flex-direction: column; }
    .who small { color: var(--wn-text-muted); font-size: .8rem; }
    .follows { margin: 0 .35rem; padding: .5rem .65rem; border-radius: .6rem; font-size: .8rem; background: var(--wn-primary-soft); color: var(--wn-text); }
    .help { background: var(--wn-warning-bg); color: var(--wn-warning-text); border-color: transparent; }
  `,
})
export class Sidebar {
  protected readonly auth = inject(AuthService);
  /**
   * Liens du menu : ceux reserves a un role n'apparaissent que pour lui. L'administrateur qui ne consulte
   * aucun senior ne voit que l'Administration (les autres pages n'auraient rien a montrer).
   */
  protected readonly features = computed(() => {
    const visible = FEATURES.filter((f) => !f.roles || this.auth.hasRole(...f.roles));
    return this.auth.hasRole('ADMIN') && !this.auth.readOnly() ? visible.filter((f) => f.roles) : visible;
  });
  protected readonly preferences = inject(PreferencesService);
  private static readonly ROLE_LABELS: Record<string, string> = {
    RETIREE: 'Retraité(e)', CAREGIVER: 'Aidant', SPECIALIST: 'Professionnel', ADMIN: 'Administrateur',
  };
  protected readonly roleLabel = computed(() =>
    this.auth.roles().map((role) => Sidebar.ROLE_LABELS[role]).join(', '));
  /** Emis a chaque navigation (ferme le menu sur mobile). */
  readonly navigate = output<void>();
}
