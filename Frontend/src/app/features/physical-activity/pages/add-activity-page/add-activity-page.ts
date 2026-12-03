import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AbstractControl, NonNullableFormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { CurrentUserService } from '../../../../core/services/current-user.service';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { toIsoDate } from '../../../../shared/utils/dates';
import { ActivityApiService } from '../../data-access/activity-api.service';
import { ActivityType, ApiError, Category } from '../../data-access/activity.models';

type Effort = 'easy' | 'medium' | 'hard';

const EFFORT_VALUE: Record<Effort, number> = { easy: 3, medium: 5, hard: 8 };

/** Formulaire « Ajouter une activite » : categorie (liste deroulante) puis type d'activite. */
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
        this.api.activityTypesOfCategory(id).subscribe({ next: (t) => this.types.set(t), error: () => this.loadError.set(true) });
      }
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

    this.api
      .createSession({
        userId: this.user.userId(),
        activityTypeId: value.activityTypeId,
        startTime: `${value.date}T${value.time}:00`,
        durationMinutes: value.durationMinutes,
        perceivedEffort: EFFORT_VALUE[value.effort],
        distanceMeters: value.distanceKm != null ? Math.round(value.distanceKm * 1000) : null,
        notes: value.notes.trim() || null,
        source: 'MANUAL',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => this.router.navigate(['/activite'], { queryParams: { ajout: typeName } }),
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
