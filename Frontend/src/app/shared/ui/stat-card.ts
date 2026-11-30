import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Icon, IconName } from './icon';

export type Tone = 'activity' | 'sleep' | 'water' | 'health' | 'calendar' | 'people' | 'home' | 'star';

/**
 * Carte de chiffre cle : pastille d'icone, titre, valeur en grand, legende.
 * Contenu supplementaire (barre de progression, statut...) via <ng-content>.
 * Avec [link], toute la carte devient un lien (chevron en haut a droite).
 */
@Component({
  selector: 'wn-stat-card',
  imports: [Icon, RouterLink, NgTemplateOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (link()) {
      <a class="wn-card card" [routerLink]="link()">
        <ng-container [ngTemplateOutlet]="body" />
      </a>
    } @else {
      <div class="wn-card card"><ng-container [ngTemplateOutlet]="body" /></div>
    }
    <ng-template #body>
      <div class="head">
        <span class="wn-tile" [attr.data-tone]="tone()"><wn-icon [name]="icon()" /></span>
        <span class="title">{{ title() }}</span>
        @if (link()) {
          <wn-icon class="chevron" name="chevron-right" />
        }
      </div>
      <p class="value" [class.wn-num]="numeric()" [class.text]="!numeric()" [class.compact]="compact()">{{ value() }}</p>
      @if (caption()) {
        <p class="caption">{{ caption() }}</p>
      }
      <ng-content />
    </ng-template>
  `,
  styles: `
    :host { display: block; }
    .card { display: block; height: 100%; color: inherit; text-decoration: none; }
    a.card:hover { border-color: var(--wn-primary); }
    a.card:focus-visible { outline: 3px solid var(--wn-focus); outline-offset: 3px; }
    .head { display: flex; align-items: center; gap: .6rem; margin-bottom: .75rem; }
    .title { font-weight: 700; font-size: .9rem; flex: 1; }
    .chevron { color: var(--wn-text-muted); }
    .value { margin: 0; font-size: 1.55rem; font-weight: 800; line-height: 1.2; }
    .value.text { font-size: 1.2rem; }
    .value.compact { font-size: 1.1rem; }
    .caption { margin: .35rem 0 0; color: var(--wn-text-muted); font-size: .85rem; }
  `,
})
export class StatCard {
  readonly icon = input.required<IconName>();
  readonly tone = input<Tone>('activity');
  readonly title = input.required<string>();
  readonly value = input.required<string>();
  readonly caption = input<string>();
  readonly link = input<string>();
  /** false pour une valeur textuelle (« Visite de Sami ») : police normale, un peu plus petite */
  readonly numeric = input(true);
  /** Valeur longue (« 23 h 20 a 6 h 30 ») : taille reduite pour tenir sur une ligne */
  readonly compact = input(false);
}
