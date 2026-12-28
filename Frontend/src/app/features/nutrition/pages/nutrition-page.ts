import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { Observable } from 'rxjs';
import { Icon, Notice, PageHeader, ProgressBar, ViewerTextPipe } from '../../../shared/ui';
import { allergensIn, recognizeAllergen } from '../../../shared/utils/allergens';
import { conditionRulesIn, conditionsOf } from '../../../shared/utils/conditions';
import {
  FOOD_CATALOG,
  PORTION_FACTOR,
  PickedFood,
  Portion,
  findFood,
  foodsFor,
  mealName,
  momentAt,
  normalize,
  pick,
  portionKcal,
  searchFoods,
  usualFoods,
} from '../data-access/food-catalog';
import { ADVICE_LABELS, Meal, MealType, NutritionDataService, NutritionDay, PreferenceType } from '../data-access/nutrition.data';

const GLASS_ML = 250;
/** Nombre de plats du repas montres avant « Voir plus ». */
const FIRST_FOODS = 12;

/** Maquettes 06 et 07 : « Repas et eau ». */
@Component({
  selector: 'wn-nutrition-page',
  imports: [PageHeader, Notice, ProgressBar, Icon, ViewerTextPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './nutrition-page.html',
  styleUrl: './nutrition-page.scss',
})
export class NutritionPage {
  private readonly data = inject(NutritionDataService);

  protected readonly day = signal<NutritionDay | null>(null);
  protected readonly adviceLabels = ADVICE_LABELS;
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
  protected readonly momentPhrase: Record<MealType, string> = {
    PETIT_DEJEUNER: 'au petit-déjeuner',
    DEJEUNER: 'au déjeuner',
    COLLATION: 'à la collation',
    DINER: 'au dîner',
  };
  protected readonly types: MealType[] = ['PETIT_DEJEUNER', 'DEJEUNER', 'COLLATION', 'DINER'];

  // ---------- Formulaire de repas : choisir plutot qu'ecrire ----------
  protected readonly portions: { value: Portion; label: string }[] = [
    { value: 'PETITE', label: 'Petite' },
    { value: 'NORMALE', label: 'Normale' },
    { value: 'GRANDE', label: 'Grande' },
  ];
  protected readonly moment = signal<MealType>(momentAt(new Date()));
  protected readonly picked = signal<PickedFood[]>([]);
  protected readonly query = signal('');
  protected readonly portion = signal<Portion>('NORMALE');
  protected readonly showAllFoods = signal(false);
  protected readonly showDetails = signal(false);
  protected readonly exactCalories = signal('');
  protected readonly catalogSize = FOOD_CATALOG.length;
  private readonly searchInput = viewChild<ElementRef<HTMLInputElement>>('search');

  private readonly pickedKeys = computed(() => new Set(this.picked().map((f) => normalize(f.nom))));
  protected readonly usual = computed(() =>
    usualFoods(this.day()?.history ?? []).filter((f) => !this.pickedKeys().has(normalize(f.nom))).slice(0, 6),
  );
  private readonly momentFoods = computed(() => {
    const usual = new Set(this.usual().map((f) => normalize(f.nom)));
    return foodsFor(this.moment()).filter((f) => !this.pickedKeys().has(normalize(f.nom)) && !usual.has(normalize(f.nom)));
  });
  protected readonly shownFoods = computed(() =>
    this.showAllFoods() ? this.momentFoods() : this.momentFoods().slice(0, FIRST_FOODS),
  );
  protected readonly hiddenFoods = computed(() => this.momentFoods().length - this.shownFoods().length);
  protected readonly results = computed(() =>
    searchFoods(this.query(), this.moment()).filter((f) => !this.pickedKeys().has(normalize(f.nom))),
  );
  /** Le texte tape ne correspond exactement a aucun plat : on propose de l'ajouter tel quel. */
  protected readonly freeText = computed(() => {
    const q = this.query().trim();
    return q.length >= 2 && !findFood(q) && !this.pickedKeys().has(normalize(q)) ? q : null;
  });
  protected readonly estimate = computed(() => portionKcal(this.picked(), this.portion()).reduce((s, k) => s + k, 0));
  protected readonly preview = computed(() => mealName(this.picked()));
  protected readonly hasEstimatedFood = computed(() => this.picked().some((f) => f.estimated));

  // ---------- Allergies du dossier sante (MS3, renvoyees par MS1 avec les idees de repas) ----------
  /** Allergies declarees ; vide si le profil sante n'a pas pu etre verifie. */
  protected readonly allergies = computed(() => {
    const s = this.day()?.suggestions;
    return s?.allergiesVerifiees ? s.allergies : [];
  });
  protected allergensOf(nom: string): string[] {
    return allergensIn(nom, this.allergies());
  }
  /** Plats choisis qui contiennent une allergie declaree : « Yaourt nature (Lactose) ». */
  protected readonly pickedWarnings = computed(() =>
    this.picked()
      .map((f) => ({ nom: f.nom, allergens: allergensIn(f.nom, this.allergies()) }))
      .filter((w) => w.allergens.length),
  );
  /** Idees de repas sans les allergies reconnues (MS1 ne repere que le nom exact). */
  protected readonly safeIdeas = computed(() =>
    (this.day()?.suggestions.repas ?? []).filter((i) => !allergensIn(i.nom, this.allergies()).length),
  );
  protected readonly hiddenIdeas = computed(() => (this.day()?.suggestions.repas.length ?? 0) - this.safeIdeas().length);

  /**
   * Rappel des plats a eviter (allergies) et a limiter (antecedents), montre AVANT de choisir.
   * Choisir un plat veut dire qu'il a ete mange : l'enregistrement n'est jamais bloque.
   */
  protected readonly avoidReminder = computed(() => {
    const avoid = this.allergies().map((a) => {
      const rule = recognizeAllergen(a);
      if (rule && !rule.foods.length) return null;         // allergie a un medicament : rien a voir avec les repas
      return { label: rule?.name ?? a, examples: rule ? rule.examples.join(', ') : `plats qui contiennent « ${a} »` };
    }).filter((x): x is { label: string; examples: string } => !!x);
    const limit = conditionsOf(this.day()?.antecedents ?? [])
      .filter((r) => r.meals)
      .map((r) => ({ label: r.name, examples: r.meals!.examples.join(', ') }));
    return avoid.length || limit.length ? { avoid, limit } : null;
  });

  // ---------- Antecedents du dossier sante (MS3) : plats a limiter, sans bloquer l'enregistrement ----------
  /** « sucré », « salé »… pour un plat concerne par un antecedent (diabete, tension…). */
  protected limitsOf(nom: string): string[] {
    return conditionRulesIn(nom, this.day()?.antecedents ?? []).map((r) => r.meals!.why);
  }
  /** Plats choisis a limiter : « Miel (diabète : sucré) ». */
  protected readonly pickedLimits = computed(() =>
    this.picked()
      .map((f) => ({ nom: f.nom, why: conditionRulesIn(f.nom, this.day()?.antecedents ?? []).map((r) => `${r.name.toLowerCase()} : ${r.meals!.why}`) }))
      .filter((w) => w.why.length),
  );

  constructor() {
    this.reload();
  }

  protected drink(): void {
    this.data.addWater(GLASS_ML).subscribe({ next: () => this.reload(), error: (e) => this.fail(e) });
  }

  protected chooseMoment(m: MealType): void {
    this.moment.set(m);
    this.showAllFoods.set(false);
  }

  protected add(food: { nom: string }): void {
    if (this.pickedKeys().has(normalize(food.nom))) return;
    this.picked.update((list) => [...list, pick(food.nom, this.moment())]);
    this.clearSearch();
    this.formError.set(null);
  }

  protected addFreeText(): void {
    const text = this.freeText();
    if (text) this.add({ nom: text });
  }

  /** Entree dans la recherche : le premier resultat, sinon le texte tel quel. */
  protected onSearchEnter(event: Event): void {
    event.preventDefault();
    this.query.set((event.target as HTMLInputElement).value);
    const first = this.results()[0];
    if (first) this.add(first);
    else this.addFreeText();
  }

  protected unpick(food: PickedFood): void {
    this.picked.update((list) => list.filter((f) => f !== food));
  }

  protected saveMeal(): void {
    const foods = this.picked();
    if (!foods.length) {
      this.formError.set('Choisissez au moins un plat, ou écrivez-le dans la recherche.');
      return;
    }
    const exact = Number(this.exactCalories().replace(',', '.'));
    if (this.showDetails() && this.exactCalories().trim() && !(exact > 0)) {
      this.formError.set('Les calories exactes doivent être un nombre supérieur à zéro, ou laissez le champ vide.');
      return;
    }
    this.formError.set(null);
    const kcal = portionKcal(foods, this.portion());
    // Calories exactes saisies : reparties entre les plats au prorata de l'estimation.
    const total = kcal.reduce((s, k) => s + k, 0) || 1;
    const calories = exact > 0 ? kcal.map((k) => Math.round((exact * k) / total)) : kcal;
    const aliments = foods.map((f, i) => ({ nom: f.nom, calories: calories[i] }));
    this.run(
      this.data.saveMeal(mealName(foods), this.moment(), aliments, this.editing() ?? undefined),
      this.editing() ? 'Repas modifié.' : 'Repas ajouté.',
      () => this.resetMeal(),
    );
  }

  /** « J'ai mange ca » sur une idee de repas : enregistre en un clic, portion normale. */
  protected ateIdea(idee: { nom: string; type: MealType }): void {
    const food = pick(idee.nom, idee.type);
    this.run(this.data.saveMeal(food.nom, idee.type, [{ nom: food.nom, calories: food.kcal }]), 'Repas ajouté.');
  }

  protected edit(meal: Meal, form: HTMLElement): void {
    this.editing.set(meal);
    this.moment.set(meal.type);
    // Les calories enregistrees deviennent la base « portion normale » de chaque plat.
    this.picked.set(
      meal.aliments.map((a) => (a.calories ? { nom: a.nom, kcal: a.calories, estimated: false } : pick(a.nom, meal.type))),
    );
    this.portion.set('NORMALE');
    this.exactCalories.set('');
    this.showDetails.set(false);
    this.formError.set(null);
    form.scrollIntoView({ behavior: 'smooth' });
  }

  /** Vide la recherche, y compris le champ lui-meme (Entree juste apres la frappe : l'ecran n'est pas encore a jour). */
  private clearSearch(): void {
    this.query.set('');
    const input = this.searchInput()?.nativeElement;
    if (input) input.value = '';
  }

  protected resetMeal(): void {
    this.editing.set(null);
    this.picked.set([]);
    this.clearSearch();
    this.portion.set('NORMALE');
    this.exactCalories.set('');
    this.showDetails.set(false);
    this.showAllFoods.set(false);
    this.formError.set(null);
    this.moment.set(momentAt(new Date()));
  }

  protected kcalFor(food: PickedFood): number {
    return Math.round((food.kcal * PORTION_FACTOR[this.portion()]) / 10) * 10;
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
