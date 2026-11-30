import { Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';

export interface Meal {
  slot: string;
  time: string | null;
  description: string | null;
}

export interface NutritionGoal {
  label: string;
  done: number;
  target: number;
}

export interface Preference {
  label: string;
  /** Contrainte medicale ou alimentaire mise en avant */
  important: boolean;
}

export interface NutritionDay {
  glassesDrunk: number;
  glassesGoal: number;
  meals: Meal[];
  idea: string;
  goals: NutritionGoal[];
  preferences: Preference[];
}

/**
 * Donnees « Repas et eau ». SIMULEES pour la demonstration.
 * Responsable MS3 : remplacer par des appels HttpClient vers le microservice Nutrition & Hydration
 * (enregistrer un verre d'eau = POST cote serveur au lieu du simple compteur local de la page).
 */
@Injectable({ providedIn: 'root' })
export class NutritionDataService {
  load(): Observable<NutritionDay> {
    return of({
      glassesDrunk: 4,
      glassesGoal: 8,
      meals: [
        { slot: 'Petit-déjeuner', time: '7 h 30', description: 'Pain complet, fromage frais, thé' },
        { slot: 'Déjeuner', time: '12 h 30', description: 'Poisson grillé, riz, salade de carottes' },
        { slot: 'Goûter', time: null, description: null },
        { slot: 'Dîner', time: null, description: null },
      ],
      idea: 'Une soupe de légumes peu salée et un yaourt sans lactose. Proposé selon vos préférences et des règles validées par une diététicienne.',
      goals: [
        { label: 'Fruits et légumes', done: 3, target: 5 },
        { label: 'Repas pris à heure fixe', done: 2, target: 3 },
      ],
      preferences: [
        { label: 'Peu salé, conseil médical', important: true },
        { label: 'Sans lactose', important: true },
        { label: "J'aime : poisson, légumes", important: false },
        { label: "J'évite : épices fortes", important: false },
      ],
    });
  }
}
