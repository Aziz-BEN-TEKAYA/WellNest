import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AbstractControl, NonNullableFormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { CurrentUserService } from '../../../../core/services/current-user.service';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { toIsoDate } from '../../../../shared/utils/dates';
import { ActivityApiService } from '../../data-access/activity-api.service';
import { ActivitySession, ActivityType, ApiError, Category } from '../../data-access/activity.models';

type Effort = 'easy' | 'medium' | 'hard';

const EFFORT_VALUE: Record<Effort, number> = { easy: 3, medium: 5, hard: 8 };

/** Formulaire « Ajouter une activite » (ou « Modifier » avec ?modifier=<id>) : categorie puis type d'activite. */
@Component({
  selector: 'wn-add-activity-page',
  imports: [ReactiveFormsModule, RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './add-activity-page.html',
  styleUrl: './add-activity-page.scss',
})
export class AddActivityPage {
  private readonly api = inject(ActivityApiService);
  private readonly user = inject(CurrentUserService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly today = toIsoDate(new Date());
  protected readonly categories = signal<Category[]>([]);
  protected readonly types = signal<ActivityType[]>([]);
  protected readonly loadError = signal(false);
  protected readonly submitError = signal<string | null>(null);
  protected readonly saving = signal(false);
  /** Seance modifiee (?modifier=<id>), sinon null : creation. */
  protected readonly editing = signal<ActivitySession | null>(null);
  /** Type a reselectionner quand la liste des activites de la categorie arrive. */
  private pendingTypeId = 0;
  protected readonly efforts: { value: Effort; label: string }[] = [
    { value: 'easy', label: 'Facile' },
    { value: 'medium', label: 'Moyen' },
    { value: 'hard', label: 'Soutenu' },
  ];

  protected readonly form = this.fb.group(
    {
      categoryId: [0, [Validators.min(1)]],
      activityTypeId: [0, [Validators.min(1)]],
      date: [this.today, [Validators.required]],
      time: [currentTime(), [Validators.required]],
      durationMinutes: [30, [Validators.required, Validators.min(1), Validators.max(600)]],
      effort: ['easy' as Effort],
      distanceKm: [null as number | null, [Validators.min(0), Validators.max(100)]],
      notes: ['', [Validators.maxLength(1000)]],
    },
    { validators: notInFuture },
  );

  constructor() {
    this.api
      .categories()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (c) => this.categories.set(c), error: () => this.loadError.set(true) });

    this.form.controls.categoryId.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((id) => {
      this.form.controls.activityTypeId.setValue(0);
      this.types.set([]);
      if (id > 0) {
        this.api.activityTypesOfCategory(id).subscribe({
          next: (t) => {
            this.types.set(t);
            if (this.pendingTypeId && t.some((x) => x.id === this.pendingTypeId)) {
              this.form.controls.activityTypeId.setValue(this.pendingTypeId);
            }
            this.pendingTypeId = 0;
          },
          error: () => this.loadError.set(true),
        });
      }
    });

    const id = Number(inject(ActivatedRoute).snapshot.queryParamMap.get('modifier'));
    if (id > 0) this.loadSession(id);
  }

  /** Pre-remplit le formulaire avec la seance a modifier. */
  private loadSession(id: number): void {
    this.api.session(id).subscribe({
      next: (s) => {
        this.editing.set(s);
        const effort: Effort = s.perceivedEffort >= 7 ? 'hard' : s.perceivedEffort >= 4 ? 'medium' : 'easy';
        this.form.patchValue({
          date: s.startTime.slice(0, 10),
          time: s.startTime.slice(11, 16),
          durationMinutes: s.durationMinutes,
          effort,
          distanceKm: s.distanceMeters ? s.distanceMeters / 1000 : null,
          notes: s.notes ?? '',
        });
        const select = (cats: Category[]) => {
          const category = cats.find((c) => c.name === s.categoryName);
          if (!category) return;
          this.pendingTypeId = s.activityTypeId;
          this.form.controls.categoryId.setValue(category.id);
        };
        if (this.categories().length) select(this.categories());
        else this.api.categories().subscribe({ next: (c) => { this.categories.set(c); select(c); } });
      },
      error: () => this.submitError.set("Cette activité est introuvable : elle a peut-être été supprimée."),
    });
  }

  protected chooseEffort(effort: Effort): void {
    this.form.controls.effort.setValue(effort);
  }

  protected showError(name: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty);
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    const value = this.form.getRawValue();
    const typeName = this.types().find((t) => t.id === value.activityTypeId)?.name ?? 'Activité';
    this.saving.set(true);
    this.submitError.set(null);

    const request = {
        userId: this.editing()?.userId ?? this.user.userId(),
        activityTypeId: value.activityTypeId,
        startTime: `${value.date}T${value.time}:00`,
        durationMinutes: value.durationMinutes,
        perceivedEffort: EFFORT_VALUE[value.effort],
        distanceMeters: value.distanceKm != null ? Math.round(value.distanceKm * 1000) : null,
        notes: value.notes.trim() || null,
        source: this.editing()?.source ?? ('MANUAL' as const),
      };
    const editing = this.editing();
    (editing ? this.api.updateSession(editing.id, request) : this.api.createSession(request))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => this.router.navigate(['/activite'], { queryParams: editing ? { modifie: typeName } : { ajout: typeName } }),
        error: (err: HttpErrorResponse) => {
          this.saving.set(false);
          this.submitError.set(toMessage(err));
        },
      });
  }
}

function currentTime(): string {
  const now = new Date();
  return `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
}

/** Le serveur refuse les seances dans le futur (@PastOrPresent) : on previent avant l'envoi. */
function notInFuture(group: AbstractControl): ValidationErrors | null {
  const { date, time } = group.value as { date: string; time: string };
  if (!date || !time) return null;
  return new Date(`${date}T${time}:00`) > new Date() ? { future: true } : null;
}

function toMessage(err: HttpErrorResponse): string {
  if (err.status === 0) return "Le service Activité ne répond pas. Vérifiez qu'il est lancé, puis réessayez.";
  const body = err.error as Partial<ApiError> | null;
  if (body?.fieldErrors && Object.keys(body.fieldErrors).length) {
    return Object.values(body.fieldErrors).join(' ');
  }
  return body?.message ?? "L'activité n'a pas pu être enregistrée.";
}
