import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Observable, forkJoin } from 'rxjs';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { ActivityApiService } from '../../data-access/activity-api.service';
import { ActivityType, ActivityTypeRequest, Category, CategoryRequest, IntensityLevel } from '../../data-access/activity.models';

export const INTENSITY_LABELS: Record<IntensityLevel, string> = { LOW: 'Doux', MODERATE: 'Modéré', HIGH: 'Soutenu' };

/** Verifie un type d'activite avant envoi (meme regles que MS2) ; null si tout va bien (exportee pour les tests). */
export function activityTypeError(r: ActivityTypeRequest): string | null {
  if (!r.name.trim()) return 'Indiquez le nom de l’activité.';
  if (r.name.length > 100) return 'Le nom ne doit pas dépasser 100 caractères.';
  if (!(r.metValue >= 1 && r.metValue <= 20)) return 'La valeur MET doit être comprise entre 1 et 20.';
  if (!r.categoryId) return 'Choisissez la catégorie.';
  return null;
}

/** Referentiel de MS2 (categories et types d'activite) : modification reservee a l'administrateur. */
@Component({
  selector: 'wn-referential-page',
  imports: [NgTemplateOutlet, RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './referential-page.html',
  styleUrl: './referential-page.scss',
})
export class ReferentialPage {
  private readonly api = inject(ActivityApiService);

  protected readonly categories = signal<Category[]>([]);
  protected readonly types = signal<ActivityType[]>([]);
  protected readonly loading = signal(true);
  protected readonly message = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** « cat-new », « cat-3 », « type-new », « type-12 » : un seul formulaire ouvert a la fois. */
  protected readonly editing = signal<string | null>(null);
  protected readonly categoryFilter = signal<number | null>(null);

  protected readonly intensities = Object.entries(INTENSITY_LABELS) as [IntensityLevel, string][];
  protected readonly intensityLabels = INTENSITY_LABELS;
  protected readonly visibleTypes = computed(() => {
    const cat = this.categoryFilter();
    return this.types()
      .filter((t) => cat === null || t.categoryId === cat)
      .sort((a, b) => a.categoryName.localeCompare(b.categoryName) || a.name.localeCompare(b.name));
  });

  constructor() {
    this.reload();
  }

  protected edit(key: string | null): void {
    this.error.set(null);
    this.editing.set(this.editing() === key ? null : key);
  }

  protected saveCategory(form: HTMLFormElement, id?: number): void {
    const v = (n: string) => (form.elements.namedItem(n) as HTMLInputElement).value.trim();
    const request: CategoryRequest = {
      name: v('name'),
      description: v('description') || null,
      icon: v('icon') || null,
      defaultIntensity: (v('intensity') || null) as IntensityLevel | null,
    };
    if (!request.name) {
      this.error.set('Indiquez le nom de la catégorie.');
      return;
    }
    this.run(this.api.saveCategory(request, id), id ? 'Catégorie modifiée.' : 'Catégorie ajoutée.');
  }

  protected deleteCategory(c: Category): void {
    if (!confirm(`Supprimer la catégorie « ${c.name} » ?`)) return;
    this.run(this.api.deleteCategory(c.id), 'Catégorie supprimée.');
  }

  protected saveType(form: HTMLFormElement, id?: number): void {
    const el = (n: string) => form.elements.namedItem(n) as HTMLInputElement;
    const request: ActivityTypeRequest = {
      name: el('name').value.trim(),
      intensity: el('intensity').value as IntensityLevel,
      metValue: Number(el('met').value.replace(',', '.')),
      suitableForSeniors: el('suitable').checked,
      description: el('description').value.trim() || null,
      categoryId: Number(el('category').value),
    };
    const problem = activityTypeError(request);
    if (problem) {
      this.error.set(problem);
      return;
    }
    this.run(this.api.saveActivityType(request, id), id ? 'Activité modifiée.' : 'Activité ajoutée.');
  }

  protected deleteType(t: ActivityType): void {
    if (!confirm(`Supprimer l’activité « ${t.name} » ?`)) return;
    this.run(this.api.deleteActivityType(t.id), 'Activité supprimée.');
  }

  private run(action: Observable<unknown>, ok: string): void {
    this.busy.set(true);
    this.error.set(null);
    action.subscribe({
      next: () => {
        this.busy.set(false);
        this.editing.set(null);
        this.message.set(ok);
        this.reload();
      },
      error: (e: HttpErrorResponse) => {
        this.busy.set(false);
        const detail: unknown = e.error?.message ?? e.error?.detail;
        this.error.set(
          e.status === 403
            ? 'Réservé à l’administrateur.'
            : (e.status === 400 || e.status === 409) && typeof detail === 'string'
              ? detail
              : 'Le service Activité ne répond pas. Réessayez plus tard.',
        );
      },
    });
  }

  private reload(): void {
    forkJoin({ categories: this.api.categories(), types: this.api.allActivityTypes() }).subscribe({
      next: ({ categories, types }) => {
        this.categories.set([...categories].sort((a, b) => a.name.localeCompare(b.name)));
        this.types.set(types);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.error.set('Le service Activité ne répond pas. Réessayez plus tard.');
      },
    });
  }
}
