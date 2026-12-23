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
  date: string;
  aliments: { nom: string }[];
  caloriesTotales: number;
  allergiesVerifiees?: boolean;
}

export type PreferenceType = 'AIME' | 'EVITE' | 'RESTRICTION';

export interface Goal {
  id: string;
  objectifCalories: number;
  objectifEau: number;
  dateDebut: string;
  dateFin: string | null;
  statut: string;
}

export interface NutritionDay {
  water: { quantiteEau: number }[];
  meals: Meal[];
  goals: Goal[];
  preferences: { id: string; libelle: string; important: boolean }[];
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

  saveMeal(nom: string, type: MealType, aliments: string[], calories: number, existing?: Meal): Observable<Meal> {
    const body = {
      utilisateurId: this.user.userId(),
      nom,
      type,
      date: existing?.date ?? this.today(),
      // Les calories saisies pour le repas sont portees par le premier aliment.
      aliments: aliments.map((a, i) => ({ nom: a, quantite: 100, calories: i === 0 ? calories : 0 })),
    };
    return existing
      ? this.http.put<Meal>(`${this.baseUrl}/meals/${existing.id}`, body)
      : this.http.post<Meal>(`${this.baseUrl}/meals`, body);
  }

  addPreference(libelle: string, type: PreferenceType): Observable<unknown> {
    return this.http.post(`${this.baseUrl}/preferences`, {
      utilisateurId: this.user.userId(), libelle, type, important: type === 'RESTRICTION',
    });
  }

  saveGoal(objectifCalories: number, objectifEau: number, goal?: Goal): Observable<unknown> {
    const body = {
      utilisateurId: this.user.userId(), objectifCalories, objectifEau,
      dateDebut: goal?.dateDebut ?? this.today(), dateFin: goal?.dateFin ?? null, statut: 'ACTIF',
    };
    return goal
      ? this.http.put(`${this.baseUrl}/goals/${goal.id}`, body)
      : this.http.post(`${this.baseUrl}/goals`, body);
  }

  remove(kind: 'meals' | 'preferences', id: string): Observable<unknown> {
    return this.http.delete(`${this.baseUrl}/${kind}/${id}`);
  }

  private today(): string {
    const d = new Date();
    return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
  }
}
