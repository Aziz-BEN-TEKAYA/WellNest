import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export interface BarDatum {
  label: string;
  value: number;
  /** Texte affiche au-dessus de la barre (ex. « 3 240 », « 7 h 10 ») */
  display: string;
}

/**
 * Histogramme simple sur 7 jours. La derniere barre (aujourd'hui) est mise en avant.
 * Ligne d'objectif en pointilles optionnelle. Accessible : tableau equivalent pour les lecteurs d'ecran.
 */
@Component({
  selector: 'wn-bar-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '[attr.data-tone]': 'tone()' },
  template: `
    <div class="chart" aria-hidden="true">
      @if (goalPercent() !== null) {
        <div class="goal" [style.bottom.%]="goalPercent()"></div>
      }
      @for (bar of bars(); track bar.label; let last = $last) {
        <div class="col">
          <div class="bar-zone">
            <span class="value wn-num" [style.bottom.%]="bar.percent">{{ bar.display }}</span>
            <div class="bar" [class.current]="last && highlightLast()" [style.height.%]="bar.percent"></div>
          </div>
          <span class="label" [class.current]="last && highlightLast()">{{ bar.label }}</span>
        </div>
      }
    </div>
    <div class="wn-visually-hidden"><table>
      <caption>{{ caption() }}</caption>
      @for (bar of data(); track bar.label) {
        <tr><th scope="row">{{ bar.label }}</th><td>{{ bar.display }}</td></tr>
      }
    </table></div>
  `,
  styles: `
    :host { display: block; --bar: var(--wn-chart-teal); --bar-current: var(--wn-chart-teal-strong); }
    :host([data-tone='night']) { --bar: var(--wn-chart-navy-soft); --bar-current: var(--wn-chart-navy); }
    .chart { position: relative; display: flex; gap: clamp(.4rem, 2vw, 1.5rem); height: 12rem; padding-top: 1.5rem; }
    .goal { position: absolute; left: 0; right: 0; border-top: 2px dotted var(--wn-text-muted); margin-bottom: 2rem; }
    .col { flex: 1; display: flex; flex-direction: column; align-items: stretch; min-width: 0; }
    .bar-zone { position: relative; flex: 1; }
    .bar { position: absolute; bottom: 0; left: 0; right: 0; background: var(--bar); border-radius: .5rem .5rem .25rem .25rem; min-height: 4px; }
    .bar.current { background: var(--bar-current); }
    .value { position: absolute; left: 0; right: 0; text-align: center; margin-bottom: .3rem; font-size: .75rem; font-weight: 700; transform: translateY(-100%); white-space: nowrap; }
    .label { text-align: center; font-size: .8rem; color: var(--wn-text-muted); padding-top: .5rem; height: 2rem; }
    .label.current { color: var(--wn-text); font-weight: 800; }
  `,
})
export class BarChart {
  readonly data = input.required<BarDatum[]>();
  readonly goal = input<number | null>(null);
  readonly caption = input('Graphique');
  readonly tone = input<'day' | 'night'>('day');
  /** Met en valeur la derniere barre (« aujourd'hui ») ; false pour un graphique sans notion de temps. */
  readonly highlightLast = input(true);

  private readonly max = computed(() => Math.max(1, this.goal() ?? 0, ...this.data().map((d) => d.value)) * 1.1);

  protected readonly bars = computed(() =>
    this.data().map((d) => ({ ...d, percent: Math.round((d.value / this.max()) * 100) })),
  );

  protected readonly goalPercent = computed(() => {
    const goal = this.goal();
    return goal ? Math.round((goal / this.max()) * 100) : null;
  });
}
