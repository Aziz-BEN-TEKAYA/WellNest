import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';

export type MealType = 'PETIT_DEJEUNER' | 'DEJEUNER' | 'DINER' | 'COLLATION';

export interface Meal {
  id: string;
  nom: string;
  type: MealType;
  aliments: { nom: string }[];
  caloriesTotales: number;
  allergiesVerifiees?: boolean;
}

export interface NutritionDay {
  water: { quantiteEau: number }[];
  meals: Meal[];
  goals: { objectifCalories: number; objectifEau: number; statut: string }[];
  preferences: { libelle: string; important: boolean }[];
  suggestions: { allergiesVerifiees: boolean; allergies: string[]; repas: { nom: string; type: MealType }[] };
}

/** Donnees « Repas et eau » servies par MS1 (/api/nutrition). */
@Injectable({ providedIn: 'root' })
export class NutritionDataService {
  private readonly http = inject(HttpClient);
  private readonly user = inject(CurrentUserService);
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/nutrition`;

  load(): Observable<NutritionDay> {
    const userId = this.user.userId();
    const date = this.today();
    return forkJoin({
      water: this.http.get<NutritionDay['water']>(`${this.baseUrl}/water`, { params: { userId, date } }),
      meals: this.http.get<Meal[]>(`${this.baseUrl}/meals`, { params: { userId, date } }),
      goals: this.http.get<NutritionDay['goals']>(`${this.baseUrl}/goals`, { params: { userId } }),
      preferences: this.http.get<NutritionDay['preferences']>(`${this.baseUrl}/preferences`, { params: { userId } }),
      suggestions: this.http.get<NutritionDay['suggestions']>(`${this.baseUrl}/meal-suggestions`, { params: { userId } }),
    });
  }

  addWater(ml: number): Observable<unknown> {
    return this.http.post(`${this.baseUrl}/water`, { utilisateurId: this.user.userId(), quantiteEau: ml });
  }

  addMeal(nom: string, type: MealType, aliments: string[], calories: number): Observable<Meal> {
    return this.http.post<Meal>(`${this.baseUrl}/meals`, {
      utilisateurId: this.user.userId(),
      nom,
      type,
      date: this.today(),
      // Les calories saisies pour le repas sont portees par le premier aliment.
      aliments: aliments.map((a, i) => ({ nom: a, quantite: 100, calories: i === 0 ? calories : 0 })),
    });
  }

  private today(): string {
    const d = new Date();
    return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
  }
}
