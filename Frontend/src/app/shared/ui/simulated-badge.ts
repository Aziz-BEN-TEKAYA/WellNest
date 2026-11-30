import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Petite etiquette en pointilles signalant des donnees de demonstration. */
@Component({
  selector: 'wn-simulated-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `{{ label() }}`,
  styles: `
    :host {
      display: inline-block; padding: .2rem .7rem; border: 1.5px dashed var(--wn-border-strong);
      border-radius: 999px; font-size: .75rem; color: var(--wn-text-muted); white-space: nowrap;
    }
  `,
})
export class SimulatedBadge {
  readonly label = input('Données simulées');
}
