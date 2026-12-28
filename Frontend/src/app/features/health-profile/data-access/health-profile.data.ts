import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, of } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { IconName, Tone } from '../../../shared/ui';

export interface Measure {
  icon: IconName;
  tone: Tone;
  title: string;
  value: string;
  caption: string;
  status: 'ok' | 'warn';
  statusLabel: string;
}

export interface DayReading {
  day: string;
  value: string;
}

export interface Appointment {
  day: number;
  month: string;
  title: string;
  details: string;
  reminder: string;
}

export interface HealthProfile {
  measures: Measure[];
  alert: { title: string; text: string } | null;
  bloodPressureWeek: DayReading[];
  appointments: Appointment[];
  record: { treatments: string[]; allergies: string[]; history: string[] };
}

export type WeatherCode = 'FOG' | 'SUNNY' | 'CLOUDY' | 'WATCH';

export interface HealthWeather {
  weatherCode: WeatherCode;
  title: string;
  message: string;
  watchedCount: number;
  periodDays: number;
  nextAppointmentTitle: string | null;
  daysUntilAppointment: number | null;
}

/**
 * Données « Ma santé ».
 * - load() reste simulé pour la démonstration.
 * - loadWeather() appelle l'endpoint météo MS3 via APP_CONFIG.apiBaseUrl.
 */
@Injectable({ providedIn: 'root' })
export class HealthProfileDataService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(APP_CONFIG, { optional: true });

  load(): Observable<HealthProfile> {
    return of({
      measures: [
        { icon: 'heart', tone: 'health', title: 'Tension', value: '12 / 8', caption: 'Ce matin à 8 h', status: 'ok', statusLabel: 'Stable' },
        { icon: 'walk', tone: 'calendar', title: 'Poids', value: '68 kg', caption: 'Lundi 9 novembre', status: 'ok', statusLabel: 'Stable' },
        { icon: 'droplet', tone: 'star', title: 'Glycémie à jeun', value: '1,05 g/L', caption: 'Hier matin', status: 'warn', statusLabel: 'À surveiller' },
      ],
      alert: {
        title: "Glycémie un peu plus haute que d'habitude",
        text: '1,05 g/L hier, contre 0,95 g/L en moyenne ce mois-ci. Si cela se répète plusieurs jours, parlez-en à votre médecin. WellNest ne pose pas de diagnostic.',
      },
      bloodPressureWeek: [
        { day: 'Mer.', value: '12/8' },
        { day: 'Jeu.', value: '13/8' },
        { day: 'Ven.', value: '12/7' },
        { day: 'Sam.', value: '12/8' },
        { day: 'Dim.', value: '13/8' },
        { day: 'Lun.', value: '12/8' },
        { day: "Aujourd'hui", value: '12/8' },
      ],
      appointments: [
        { day: 12, month: 'nov.', title: 'Médecin généraliste', details: 'Jeudi à 10 h 30, cabinet du quartier', reminder: 'Rappel la veille' },
        { day: 24, month: 'nov.', title: 'Prise de sang', details: 'Mardi à 9 h, laboratoire, venir à jeun', reminder: 'Rappel la veille' },
      ],
      record: {
        treatments: ['Comprimé pour la tension, 1 le matin', 'Vitamine D, 1 fois par semaine'],
        allergies: ['Pénicilline', 'Pollen de graminées'],
        history: ['Tension élevée depuis 2015', 'Opération du genou en 2019'],
      },
    });
  }

  loadWeather(profileId = 1): Observable<HealthWeather | null> {
    const baseUrl = (this.config?.apiBaseUrl ?? '').replace(/\/+$/, '');
    const url = `${baseUrl}/api/health/profiles/${profileId}/weather`;

    return this.http.get<HealthWeather>(url).pipe(
      catchError(() => of(null))
    );
  }
}
