import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Icon } from './icon';

/** Pastille de statut : « Stable » (vert) ou « A surveiller » (jaune). */
@Component({
  selector: 'wn-status-chip',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '[attr.data-variant]': 'variant()' },
  template: `<wn-icon [name]="variant() === 'ok' ? 'check' : 'info'" /><ng-content />`,
  styles: `
    :host {
      display: inline-flex; align-items: center; gap: .35rem; margin-top: .6rem;
      padding: .25rem .65rem; border-radius: 999px; font-size: .8rem; font-weight: 700;
      background: var(--wn-success-bg); color: var(--wn-success-text);
    }
    :host([data-variant='warn']) { background: var(--wn-warning-bg); color: var(--wn-warning-text); }
  `,
})
export class StatusChip {
  readonly variant = input<'ok' | 'warn'>('ok');
}
