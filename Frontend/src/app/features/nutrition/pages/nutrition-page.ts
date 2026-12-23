import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Icon, Notice, PageHeader, ProgressBar } from '../../../shared/ui';
import { MealType, NutritionDataService, NutritionDay } from '../data-access/nutrition.data';

const GLASS_ML = 250;

/** Maquettes 06 et 07 : « Repas et eau ». */
@Component({
  selector: 'wn-nutrition-page',
  imports: [PageHeader, Notice, ProgressBar, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './nutrition-page.html',
  styleUrl: './nutrition-page.scss',
})
export class NutritionPage {
  private readonly data = inject(NutritionDataService);

  protected readonly day = signal<NutritionDay | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly goal = computed(() => this.day()?.goals.find((g) => g.statut === 'ACTIF'));
  protected readonly water = computed(() => this.day()?.water.reduce((s, w) => s + w.quantiteEau, 0) ?? 0);
  protected readonly calories = computed(() => this.day()?.meals.reduce((s, m) => s + m.caloriesTotales, 0) ?? 0);
  protected readonly glasses = computed(() => Math.floor(this.water() / GLASS_ML));
  protected readonly glassSlots = computed(() =>
    Array.from({ length: Math.ceil((this.goal()?.objectifEau ?? 2000) / GLASS_ML) }, (_, i) => i),
  );
  protected readonly labels: Record<MealType, string> = {
    PETIT_DEJEUNER: 'Petit-déjeuner',
    DEJEUNER: 'Déjeuner',
    DINER: 'Dîner',
    COLLATION: 'Collation',
  };
  protected readonly types = Object.keys(this.labels) as MealType[];

  constructor() {
    this.reload();
  }

  protected drink(): void {
    this.data.addWater(GLASS_ML).subscribe({ next: () => this.reload(), error: (e) => this.fail(e) });
  }

  protected addMeal(nom: string, type: string, ingredients: string, calories: string): void {
    const aliments = ingredients.split(',').map((a) => a.trim()).filter(Boolean);
    if (!nom.trim() || !aliments.length) {
      this.formError.set(!nom.trim() ? 'Indiquez le nom du repas.' : 'Indiquez au moins un aliment.');
      return;
    }
    this.formError.set(null);
    this.data.addMeal(nom.trim(), type as MealType, aliments, Number(calories) || 0).subscribe({
      next: (meal) => {
        this.message.set(
          meal.allergiesVerifiees === false
            ? 'Repas enregistré. Vérifiez les allergènes : le profil santé est indisponible.'
            : 'Repas enregistré.',
        );
        this.reload();
      },
      error: (e) => this.fail(e),
    });
  }

  private reload(): void {
    this.data.load().subscribe({ next: (d) => this.day.set(d), error: (e) => this.fail(e) });
  }

  private fail(e: HttpErrorResponse): void {
    this.message.set(e.error?.erreur ?? 'Le service Repas et eau ne répond pas. Réessayez plus tard.');
  }
}
