import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon } from './icon';

/**
 * En-tete de page : lien « Retour a l'accueil », titre, sous-titre et action principale
 * (projetee via <ng-content select="[action]">).
 */
@Component({
  selector: 'wn-page-header',
  imports: [RouterLink, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (backLink()) {
      <a class="wn-btn wn-btn--outline wn-btn--small back" routerLink="/accueil">
        <wn-icon name="chevron-left" /> Retour à l'accueil
      </a>
    }
    <div class="row">
      <div>
        @if (overline()) {
          <p class="overline">{{ overline() }}</p>
        }
        <h1>{{ title() }}</h1>
        @if (subtitle()) {
          <p class="subtitle">{{ subtitle() }}</p>
        }
      </div>
      <ng-content select="[action]" />
    </div>
  `,
  styles: `
    :host { display: block; margin-bottom: 1.5rem; }
    .back { margin-bottom: 1.25rem; }
    .row { display: flex; align-items: flex-start; justify-content: space-between; gap: 1rem; flex-wrap: wrap; }
    h1 { margin: 0; }
    .subtitle { margin: .35rem 0 0; color: var(--wn-text-muted); }
    .overline { margin: 0 0 .25rem; color: var(--wn-text-muted); font-size: .85rem; }
  `,
})
export class PageHeader {
  readonly title = input.required<string>();
  readonly subtitle = input<string>();
  readonly overline = input<string>();
  readonly backLink = input(true);
}
