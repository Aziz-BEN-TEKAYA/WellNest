import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { HealthProfileDataService, HealthWeather } from '../../data-access/health-profile.data';

/** « Meteo de sante » : resume des 7 derniers jours (mesures a surveiller, prochain rendez-vous). */
@Component({
  selector: 'wn-health-weather-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (weather(); as w) {
      <section class="wn-card wn-section weather" [attr.data-code]="w.weatherCode" aria-label="Météo de santé">
        <div class="wn-section-head">
          <h2>{{ w.title }}</h2>
          <span class="wn-small wn-muted">{{ w.watchedCount }} à surveiller · {{ w.periodDays }} jours</span>
        </div>
        <p>{{ w.message }}</p>
        @if (w.nextAppointmentTitle) {
          <p class="wn-small">
            Prochain rendez-vous : <strong>{{ w.nextAppointmentTitle }}</strong>
            @if (days(); as d) { ({{ d }}) }
          </p>
        }
      </section>
    }
  `,
  styles: `
    .weather { border-left: 6px solid var(--wn-border-strong); }
    .weather[data-code='SUNNY'] { border-left-color: var(--wn-success-text, #2e7d32); }
    .weather[data-code='CLOUDY'] { border-left-color: var(--wn-primary, #0277bd); }
    .weather[data-code='WATCH'] { border-left-color: var(--wn-warning-text, #b45309); }
    p { margin: .4rem 0 0; }
  `,
})
export class HealthWeatherCard {
  private readonly data = inject(HealthProfileDataService);
  readonly profileId = input.required<number>();

  protected readonly weather = signal<HealthWeather | null>(null);
  protected readonly days = computed(() => {
    const d = this.weather()?.daysUntilAppointment;
    if (d === null || d === undefined) return null;
    return d === 0 ? "aujourd'hui" : d === 1 ? 'demain' : `dans ${d} jours`;
  });

  constructor() {
    effect((onCleanup) => {
      const sub = this.data.weather(this.profileId()).subscribe((w) => this.weather.set(w));
      onCleanup(() => sub.unsubscribe());
    });
  }
}
