import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { Router, RouterOutlet } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { AccountLinkService } from '../services/account-link.service';
import { Sidebar } from './sidebar';
import { Icon } from '../../shared/ui';
import { AssistantPanel } from '../../features/assistant/ui/assistant-panel';
import { deName } from '../../shared/utils/french';

/** Mise en page commune : menu a gauche (repliable sur mobile) et contenu de la page a droite. */
@Component({
  selector: 'wn-shell',
  imports: [RouterOutlet, Sidebar, Icon, AssistantPanel],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a class="skip-link" href="#contenu">Aller au contenu</a>
    <header class="mobile-bar">
      <button type="button" class="wn-btn wn-btn--outline wn-btn--small" (click)="menuOpen.set(!menuOpen())"
              [attr.aria-expanded]="menuOpen()" aria-controls="menu">
        {{ menuOpen() ? 'Fermer le menu' : 'Menu' }}
      </button>
      <span class="mobile-brand"><wn-icon name="leaf" /> WellNest</span>
    </header>
    <aside id="menu" class="sidebar" [class.open]="menuOpen()">
      <wn-sidebar (navigate)="menuOpen.set(false)" />
    </aside>
    <main id="contenu" tabindex="-1">
      @if (auth.viewedSenior(); as s) {
        <div class="readonly-bar" role="status">
          <wn-icon name="shield" />
          <p><strong>Lecture seule.</strong> Vous consultez les données {{ deName(s.name) }}.</p>
          <button type="button" class="wn-btn wn-btn--outline wn-btn--small" (click)="backToList()">Changer de retraité(e)</button>
        </div>
      }
      <div class="page" [class.wn-readonly]="auth.readOnly()"><router-outlet /></div>
    </main>
    @if (auth.hasRole('RETIREE') && !auth.readOnly()) {
      <wn-assistant-panel />
    }
  `,
  styles: `
    :host { display: grid; grid-template-columns: 14.5rem 1fr; min-height: 100vh; }
    .sidebar { position: sticky; top: 0; height: 100vh; overflow-y: auto; background: var(--wn-surface); border-right: 1px solid var(--wn-border); }
    main { min-width: 0; outline: none; }
    .page { max-width: 62rem; margin: 0 auto; padding: 2rem clamp(1rem, 4vw, 2.5rem) 4rem; }
    .mobile-bar { display: none; }
    .readonly-bar {
      position: sticky; top: 0; z-index: 3; display: flex; align-items: center; flex-wrap: wrap; gap: .5rem 1rem;
      padding: .7rem clamp(1rem, 4vw, 2.5rem); background: var(--wn-warning-bg); color: var(--wn-warning-text);
      border-bottom: 1px solid var(--wn-border);
    }
    .readonly-bar p { margin: 0; flex: 1; min-width: 12rem; }
    .skip-link { position: absolute; left: -999px; top: .5rem; z-index: 10; background: var(--wn-primary); color: var(--wn-on-primary); padding: .6rem 1rem; border-radius: .5rem; }
    .skip-link:focus { left: .5rem; }
    @media (max-width: 860px) {
      :host { grid-template-columns: 1fr; }
      .mobile-bar { display: flex; align-items: center; gap: 1rem; padding: .75rem 1rem; background: var(--wn-surface); border-bottom: 1px solid var(--wn-border); position: sticky; top: 0; z-index: 5; }
      .mobile-brand { display: flex; align-items: center; gap: .4rem; font-weight: 800; }
      .sidebar { display: none; position: fixed; inset: 3.8rem 0 0 0; height: auto; z-index: 4; }
      .sidebar.open { display: block; }
      .readonly-bar { top: 3.8rem; }
    }
  `,
})
export class Shell {
  protected readonly deName = deName;
  protected readonly menuOpen = signal(false);
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  constructor() {
    // Proche aidant ou professionnel : relie son compte au contact cree par la personne retraitee (MS5).
    inject(AccountLinkService).linkOnce();
  }

  protected backToList(): void {
    this.auth.viewSenior(null);
    void this.router.navigateByUrl('/administration');
  }
}
