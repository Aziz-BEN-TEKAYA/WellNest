import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Pastille de date (jour + mois abrege), mise en avant pour l'evenement le plus proche. */
@Component({
  selector: 'wn-date-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '[class.highlight]': 'highlight()' },
  template: `<span class="day wn-num">{{ day() }}</span><span class="month">{{ month() }}</span>`,
  styles: `
    :host {
      display: inline-flex; flex-direction: column; align-items: center; justify-content: center;
      width: 3rem; padding: .3rem 0; border-radius: .6rem; border: 1.5px solid var(--wn-border);
      background: var(--wn-surface); color: var(--wn-primary-strong); flex-shrink: 0;
    }
    :host(.highlight) { background: var(--wn-primary-soft); border-color: transparent; }
    .day { font-size: 1.1rem; font-weight: 800; line-height: 1.1; }
    .month { font-size: .7rem; }
  `,
})
export class DateBadge {
  readonly day = input.required<string | number>();
  readonly month = input.required<string>();
  readonly highlight = input(false);
}
