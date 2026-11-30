import { Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';

export interface DailyReport {
  goingWell: string[];
  toWatch: string[];
  ideas: string[];
}

/**
 * Rapport du jour. SIMULE pour la demonstration.
 * A brancher sur l'AI Engine (MS7) : GET /api/v1/ai/users/{id}/daily-report.
 */
@Injectable({ providedIn: 'root' })
export class DailyReportDataService {
  load(): Observable<DailyReport> {
    return of({
      goingWell: [
        "Vous avez bien dormi : 7 h 10 cette nuit, comme d'habitude.",
        'Votre tension est stable depuis une semaine.',
        "Vous avez participé à l'atelier mémoire de jeudi.",
      ],
      toWatch: [
        'Vous avez un peu moins marché cette semaine : 3 900 pas par jour au lieu de 4 600.',
        "Hier, vous avez bu 4 verres d'eau. L'objectif est de 8 verres.",
      ],
      ideas: [
        'Une marche tranquille de 15 minutes après le déjeuner.',
        "Un grand verre d'eau à chaque repas.",
        "Pourquoi ne pas appeler une amie cet après-midi ?",
      ],
    });
  }
}
