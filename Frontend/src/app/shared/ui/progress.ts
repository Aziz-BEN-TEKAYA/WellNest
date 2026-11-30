import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/** Barre de progression horizontale (0 a 100 %). */
@Component({
  selector: 'wn-progress-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    role: 'progressbar',
    '[attr.aria-valuenow]': 'clamped()',
    'aria-valuemin': '0',
    'aria-valuemax': '100',
    '[attr.aria-label]': 'label()',
  },
  template: `<span [style.width.%]="clamped()"></span>`,
  styles: `
    :host { display: block; height: .55rem; border-radius: 999px; background: var(--wn-track); overflow: hidden; margin: .6rem 0 .4rem; }
    span { display: block; height: 100%; border-radius: inherit; background: linear-gradient(90deg, var(--wn-chart-teal-mid), var(--wn-primary)); }
  `,
})
export class ProgressBar {
  readonly value = input.required<number>();
  readonly label = input('Progression');
  protected readonly clamped = computed(() => Math.max(0, Math.min(100, Math.round(this.value()))));
}

/** Anneau de progression avec le pourcentage au centre. */
@Component({
  selector: 'wn-progress-ring',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg viewBox="0 0 36 36" role="img" [attr.aria-label]="clamped() + ' % de l\\'objectif'">
      <circle cx="18" cy="18" r="15.9" class="track" />
      <circle cx="18" cy="18" r="15.9" class="value" [attr.stroke-dasharray]="clamped() + ' 100'" />
    </svg>
    <span class="label">{{ clamped() }} %</span>
  `,
  styles: `
    :host { position: relative; display: inline-grid; place-items: center; width: 4.2rem; height: 4.2rem; flex-shrink: 0; }
    svg { width: 100%; height: 100%; transform: rotate(-90deg); }
    circle { fill: none; stroke-width: 3.6; }
    .track { stroke: var(--wn-track); }
    .value { stroke: var(--wn-primary); stroke-linecap: round; }
    .label { position: absolute; font-size: .7rem; font-weight: 800; }
  `,
})
export class ProgressRing {
  readonly value = input.required<number>();
  protected readonly clamped = computed(() => Math.max(0, Math.min(100, Math.round(this.value()))));
}
