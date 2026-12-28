import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { CurvePoint, HabitCurve } from '../data-access/daily-report.data';

const W = 640;
const H = 220;
const PAD = { top: 28, right: 20, bottom: 30, left: 12 };

interface Slot {
  x: number;
  y: number | null;
  point: CurvePoint;
  label: string;
  forecast: boolean;
  unusual: boolean;
}

/**
 * Courbe d'une habitude : les 28 derniers jours (trait plein), la reference du senior (pointilles gris)
 * et la prevision a 7 jours (tirets). Les journees inhabituelles sont entourees.
 * Survol ou fleches du clavier : la valeur du jour. Un tableau equivalent est lu par les lecteurs d'ecran.
 */
@Component({
  selector: 'wn-habit-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="frame" tabindex="0" role="img" [attr.aria-label]="summary()"
         (keydown)="onKey($event)" (blur)="active.set(null)">
      <div class="plot">
      <svg [attr.viewBox]="'0 0 ' + width + ' ' + height" preserveAspectRatio="none" aria-hidden="true"
           (pointermove)="onMove($event)" (pointerleave)="active.set(null)">
        <line class="axis" [attr.x1]="pad.left" [attr.x2]="width - pad.right" [attr.y1]="bottom" [attr.y2]="bottom" />
        @if (baselineY(); as by) {
          <line class="baseline" [attr.x1]="pad.left" [attr.x2]="width - pad.right" [attr.y1]="by" [attr.y2]="by" />
        }
        @if (todayX(); as tx) {
          <line class="today" [attr.x1]="tx" [attr.x2]="tx" [attr.y1]="pad.top" [attr.y2]="bottom" />
        }
        <path class="line" [attr.d]="linePath()" />
        @if (forecastPath()) {
          <path class="forecast" [attr.d]="forecastPath()" />
        }
        @for (s of isolatedSlots(); track s.point.date) {
          <circle class="lone" [attr.cx]="s.x" [attr.cy]="s.y" r="4" />
        }
        @for (s of unusualSlots(); track s.point.date) {
          <circle class="unusual" [attr.cx]="s.x" [attr.cy]="s.y" r="7" />
        }
        @if (activeSlot(); as a) {
          <line class="cross" [attr.x1]="a.x" [attr.x2]="a.x" [attr.y1]="pad.top" [attr.y2]="bottom" />
          @if (a.y !== null) {
            <circle class="dot" [attr.cx]="a.x" [attr.cy]="a.y" r="5" />
          }
        }
      </svg>
      @if (curve().baselineDisplay) {
        <span class="tag tag--baseline" [style.top.%]="baselineTop()">Vos habitudes : {{ curve().baselineDisplay }}</span>
      }
      @if (forecastEnd(); as f) {
        <span class="tag tag--forecast">Dans 7 jours : ≈ {{ f.display }}</span>
      }
      @if (activeSlot(); as a) {
        <div class="tip" [style.left.%]="(a.x / width) * 100" [class.tip--left]="a.x > width * 0.6">
          <strong>{{ a.label }}</strong>
          <span>{{ a.forecast ? 'Prévision : ≈ ' : '' }}{{ a.point.display ?? 'Pas de donnée' }}</span>
          @if (a.unusual) { <span class="tip-warn">Journée inhabituelle</span> }
        </div>
      }
      </div>
      <div class="axis-labels" aria-hidden="true">
        <span>Il y a 4 semaines</span><span>Hier</span><span>Dans 7 jours</span>
      </div>
    </div>
    <div class="wn-visually-hidden"><table>
      <caption>{{ curve().label }} : valeurs des derniers jours</caption>
      <tr><th scope="col">Jour</th><th scope="col">Valeur</th></tr>
      @for (s of slots(); track s.point.date + s.forecast) {
        <tr><th scope="row">{{ s.label }}</th><td>{{ s.forecast ? 'Prévision : ' : '' }}{{ s.point.display ?? 'Pas de donnée' }}</td></tr>
      }
    </table></div>
  `,
  styles: `
    :host { display: block; }
    .frame { position: relative; padding-top: 1.6rem; border-radius: .6rem; outline-offset: 4px; }
    .frame:focus-visible { outline: 3px solid var(--wn-focus); }
    .plot { position: relative; height: 13rem; }
    svg { display: block; width: 100%; height: 100%; overflow: visible; touch-action: pan-y; }
    .axis { stroke: var(--wn-border-strong); stroke-width: 1; }
    .baseline { stroke: var(--wn-text-muted); stroke-width: 1.5; stroke-dasharray: 2 5; stroke-linecap: round; vector-effect: non-scaling-stroke; }
    .today { stroke: var(--wn-border); stroke-width: 1; vector-effect: non-scaling-stroke; }
    .line, .forecast { fill: none; stroke: var(--wn-series-1); stroke-width: 2.5; stroke-linejoin: round; stroke-linecap: round; vector-effect: non-scaling-stroke; }
    .forecast { stroke-dasharray: 7 6; opacity: .85; }
    .lone { fill: var(--wn-series-1); }
    .unusual { fill: var(--wn-surface); stroke: var(--wn-warning-text); stroke-width: 2.5; vector-effect: non-scaling-stroke; }
    .cross { stroke: var(--wn-text-muted); stroke-width: 1; vector-effect: non-scaling-stroke; }
    .dot { fill: var(--wn-series-1); stroke: var(--wn-surface); stroke-width: 2; vector-effect: non-scaling-stroke; }
    .tag { position: absolute; font-size: .8rem; font-weight: 700; color: var(--wn-text-muted); background: var(--wn-surface); padding: 0 .3rem; transform: translateY(-115%); pointer-events: none; white-space: nowrap; }
    .tag--baseline { left: .2rem; }
    .tag--forecast { right: 0; top: 0; color: var(--wn-text); }
    .tip { position: absolute; top: .2rem; transform: translateX(.6rem); display: grid; gap: .1rem; min-width: 9rem; padding: .45rem .6rem; border-radius: .6rem; background: var(--wn-text); color: var(--wn-surface); font-size: .85rem; pointer-events: none; z-index: 1; }
    .tip--left { transform: translateX(calc(-100% - .6rem)); }
    .tip-warn { font-weight: 800; }
    .axis-labels { display: flex; justify-content: space-between; gap: .5rem; white-space: nowrap; font-size: .8rem; color: var(--wn-text-muted); }
    .axis-labels span:nth-child(2) { margin-left: auto; margin-right: 18%; }
  `,
})
export class HabitChart {
  readonly curve = input.required<HabitCurve>();
  /** Dates (AAAA-MM-JJ) des journees inhabituelles a entourer. */
  readonly unusualDates = input<string[]>([]);

  protected readonly width = W;
  protected readonly height = H;
  protected readonly pad = PAD;
  protected readonly bottom = H - PAD.bottom;
  protected readonly active = signal<number | null>(null);

  private readonly total = computed(() => this.curve().points.length + Math.max(0, this.curve().forecast.length ? 7 : 0));
  private readonly step = computed(() => (W - PAD.left - PAD.right) / Math.max(1, this.total() - 1));

  private readonly range = computed(() => {
    const c = this.curve();
    const values = [...c.points, ...c.forecast].map((p) => p.value).filter((v): v is number => v !== null);
    if (c.baseline !== null) values.push(c.baseline);
    const min = Math.min(...values);
    const max = Math.max(...values);
    const margin = (max - min || Math.abs(max) || 1) * 0.15;
    return { min: min - margin, max: max + margin };
  });

  private y(value: number): number {
    const { min, max } = this.range();
    return PAD.top + (1 - (value - min) / (max - min)) * (this.bottom - PAD.top);
  }

  protected readonly slots = computed<Slot[]>(() => {
    const c = this.curve();
    const unusual = new Set(this.unusualDates());
    const known = c.points.map((p, i) => ({
      x: PAD.left + i * this.step(),
      y: p.value === null ? null : this.y(p.value),
      point: p,
      label: dayLabel(p.date),
      forecast: false,
      unusual: unusual.has(p.date),
    }));
    const end = c.forecast[1];
    if (!end || end.value === null) return known;
    const start = c.forecast[0].value ?? end.value;
    const extra = Array.from({ length: 7 }, (_, i) => {
      const value = start + ((end.value! - start) * (i + 1)) / 7;
      const date = shift(c.forecast[0].date, i + 1);
      return {
        x: PAD.left + (c.points.length + i) * this.step(),
        y: this.y(value),
        point: { date, value, display: i === 6 ? end.display : null },
        label: dayLabel(date),
        forecast: true,
        unusual: false,
      };
    });
    return [...known, ...extra];
  });

  protected readonly linePath = computed(() => {
    let d = '';
    let pen = false;
    for (const s of this.slots().filter((x) => !x.forecast)) {
      if (s.y === null) {
        pen = false;
        continue;
      }
      d += `${pen ? 'L' : 'M'}${s.x.toFixed(1)},${s.y.toFixed(1)}`;
      pen = true;
    }
    return d;
  });

  protected readonly forecastPath = computed(() => {
    const c = this.curve();
    if (c.forecast.length < 2 || c.forecast[0].value === null || c.forecast[1].value === null) return null;
    const lastX = PAD.left + (c.points.length - 1) * this.step();
    const endX = PAD.left + (this.total() - 1) * this.step();
    return `M${lastX.toFixed(1)},${this.y(c.forecast[0].value).toFixed(1)}L${endX.toFixed(1)},${this.y(c.forecast[1].value).toFixed(1)}`;
  });

  protected readonly forecastEnd = computed(() => {
    const f = this.curve().forecast;
    return f.length === 2 && f[1].display ? f[1] : null;
  });

  protected readonly baselineY = computed(() => {
    const b = this.curve().baseline;
    return b === null ? null : this.y(b);
  });

  protected readonly baselineTop = computed(() => ((this.baselineY() ?? 0) / H) * 100);

  protected readonly todayX = computed(() =>
    this.curve().forecast.length ? PAD.left + (this.curve().points.length - 1) * this.step() : null,
  );

  /** Un jour connu entre deux jours sans donnee : aucun trait ne le relie, on le montre par un point. */
  protected readonly isolatedSlots = computed(() => {
    const known = this.slots().filter((s) => !s.forecast);
    return known.filter((s, i) => s.y !== null && known[i - 1]?.y == null && known[i + 1]?.y == null);
  });

  protected readonly unusualSlots = computed(() => this.slots().filter((s) => s.unusual && s.y !== null));
  protected readonly activeSlot = computed(() => {
    const i = this.active();
    return i === null ? null : (this.slots()[i] ?? null);
  });

  protected readonly summary = computed(() => {
    const c = this.curve();
    const parts = [`Courbe : ${c.label} sur les 4 dernières semaines.`];
    if (c.baselineDisplay) parts.push(`Vos habitudes : ${c.baselineDisplay}.`);
    const f = this.forecastEnd();
    if (f) parts.push(`Prévision dans 7 jours : environ ${f.display}.`);
    parts.push('Flèches gauche et droite pour lire chaque jour.');
    return parts.join(' ');
  });

  protected onMove(event: PointerEvent): void {
    const svg = event.currentTarget as SVGSVGElement;
    const box = svg.getBoundingClientRect();
    const x = ((event.clientX - box.left) / box.width) * W;
    const i = Math.round((x - PAD.left) / this.step());
    this.active.set(Math.min(this.slots().length - 1, Math.max(0, i)));
  }

  protected onKey(event: KeyboardEvent): void {
    const last = this.slots().length - 1;
    const current = this.active() ?? last - (this.curve().forecast.length ? 7 : 0);
    if (event.key === 'ArrowLeft') this.active.set(Math.max(0, current - 1));
    else if (event.key === 'ArrowRight') this.active.set(Math.min(last, current + 1));
    else if (event.key === 'Escape') this.active.set(null);
    else return;
    event.preventDefault();
  }
}

function dayLabel(iso: string): string {
  const [y, m, d] = iso.split('-').map(Number);
  const text = new Date(y, m - 1, d).toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' });
  return text.charAt(0).toUpperCase() + text.slice(1);
}

function shift(iso: string, days: number): string {
  const [y, m, d] = iso.split('-').map(Number);
  const date = new Date(y, m - 1, d + days);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${p(date.getMonth() + 1)}-${p(date.getDate())}`;
}
