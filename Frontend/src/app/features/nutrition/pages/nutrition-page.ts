import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { Icon, Notice, PageHeader, ProgressBar } from '../../../shared/ui';
import { Meal, MealType, NutritionDataService, NutritionDay, PreferenceType } from '../data-access/nutrition.data';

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
  protected readonly editing = signal<Meal | null>(null);
  protected readonly busy = signal(false);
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

  protected saveMeal(form: HTMLFormElement): void {
    const nom = this.field(form, 'nom').value.trim();
    const aliments = this.field(form, 'aliments').value.split(',').map((x) => x.trim()).filter(Boolean);
    if (!nom || !aliments.length) {
      this.formError.set(!nom ? 'Indiquez le nom du repas.' : 'Indiquez au moins un aliment.');
      return;
    }
    this.formError.set(null);
    const type = this.field(form, 'type').value as MealType;
    const calories = Number(this.field(form, 'calories').value) || 0;
    this.run(this.data.saveMeal(nom, type, aliments, calories, this.editing() ?? undefined), 'Repas enregistré.', () =>
      this.cancelEdit(form),
    );
  }

  protected edit(meal: Meal, form: HTMLFormElement): void {
    this.editing.set(meal);
    this.field(form, 'nom').value = meal.nom;
    this.field(form, 'type').value = meal.type;
    this.field(form, 'aliments').value = meal.aliments.map((x) => x.nom).join(', ');
    this.field(form, 'calories').value = String(meal.caloriesTotales);
    form.scrollIntoView({ behavior: 'smooth' });
  }

  protected cancelEdit(form: HTMLFormElement): void {
    this.editing.set(null);
    this.formError.set(null);
    form.reset();
  }

  protected remove(kind: 'meals' | 'preferences', id: string): void {
    this.run(this.data.remove(kind, id), 'Supprimé.');
  }

  protected addPreference(form: HTMLFormElement): void {
    const libelle = this.field(form, 'libelle').value.trim();
    if (!libelle) {
      this.message.set('Indiquez la préférence.');
      return;
    }
    const type = this.field(form, 'kind').value as PreferenceType;
    this.run(this.data.addPreference(libelle, type), 'Préférence ajoutée.', () => form.reset());
  }

  protected saveGoal(calories: string, water: string): void {
    if (!(Number(calories) > 0 && Number(water) > 0)) {
      this.message.set('Indiquez des objectifs supérieurs à zéro.');
      return;
    }
    this.run(this.data.saveGoal(Number(calories), Number(water), this.goal()), 'Objectifs enregistrés.');
  }

  private field(form: HTMLFormElement, name: string): HTMLInputElement {
    return form.elements.namedItem(name) as HTMLInputElement;
  }

  private run(action: Observable<unknown>, ok: string, after?: () => void): void {
    this.busy.set(true);
    action.subscribe({
      next: (result) => {
        this.busy.set(false);
        const unchecked = (result as Meal | null)?.allergiesVerifiees === false;
        this.message.set(unchecked ? `${ok} Vérifiez les allergènes : le profil santé est indisponible.` : ok);
        after?.();
        this.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.fail(e);
      },
    });
  }

  private reload(): void {
    this.data.load().subscribe({ next: (d) => this.day.set(d), error: (e) => this.fail(e) });
  }

  private fail(e: HttpErrorResponse): void {
    this.message.set(e.error?.erreur ?? 'Le service Repas et eau ne répond pas. Réessayez plus tard.');
  }
}
