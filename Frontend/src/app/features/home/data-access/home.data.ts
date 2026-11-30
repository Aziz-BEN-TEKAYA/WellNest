import { Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';
import { IconName, Tone } from '../../../shared/ui';

export interface TodayCard {
  icon: IconName;
  tone: Tone;
  title: string;
  value: string;
  caption: string;
  link: string;
  /** false si la valeur est un texte (rendez-vous, visite) */
  numeric?: boolean;
  /** Barre de progression (pas) en % */
  progress?: number;
  /** Verres d'eau : bus / objectif */
  glasses?: { drunk: number; goal: number };
}

export interface HomeSummary {
  dailySummary: string;
  cards: TodayCard[];
}

/**
 * Donnees de l'accueil. SIMULEES pour la demonstration.
 * A terme : resume fourni par l'AI Engine (MS7, /users/{id}/daily-report) et
 * chiffres fournis par chaque microservice.
 */
@Injectable({ providedIn: 'root' })
export class HomeDataService {
  load(): Observable<HomeSummary> {
    return of({
      dailySummary:
        "Belle journée hier ! Vous avez marché un peu plus que d'habitude et bien dormi. Pensez à boire un verre d'eau ce matin.",
      cards: [
        { icon: 'walk', tone: 'activity', title: 'Mes pas', value: '3 240', caption: 'Objectif : 4 000 pas', link: '/activite', progress: 81 },
        { icon: 'moon', tone: 'sleep', title: 'Mon sommeil', value: '7 h 10', caption: 'Nuit calme, réveillée une fois', link: '/sommeil-et-humeur' },
        { icon: 'droplet', tone: 'water', title: 'Eau bue', value: '4 verres', caption: 'Objectif : 8 verres', link: '/repas-et-eau', glasses: { drunk: 4, goal: 8 } },
        { icon: 'heart', tone: 'health', title: 'Ma tension', value: '12 / 8', caption: 'Mesurée ce matin à 8 h', link: '/sante' },
        { icon: 'calendar', tone: 'calendar', title: 'Prochain rendez-vous', value: 'Jeudi 12 nov., 10 h 30', caption: 'Médecin généraliste', link: '/sante', numeric: false },
        { icon: 'users', tone: 'people', title: 'Mes proches', value: 'Visite de Sami', caption: 'Samedi à 15 h', link: '/mes-proches', numeric: false },
      ],
    });
  }
}
