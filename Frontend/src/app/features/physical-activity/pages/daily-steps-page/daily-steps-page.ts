import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AbstractControl, NonNullableFormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Observable, catchError, map, of, startWith, switchMap, tap } from 'rxjs';
import { CurrentUserService } from '../../../../core/services/current-user.service';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { toIsoDate } from '../../../../shared/utils/dates';
import { ActivityApiService } from '../../data-access/activity-api.service';
import { ApiError, DailySummary } from '../../data-access/activity.models';

const WHOLE_NUMBER = Validators.pattern(/^\d+$/);
const MINUTES_PER_DAY = 1440;

/** Formulaire « Mes pas du jour » : cree le resume de la journee, ou corrige celui qui existe deja. */
@Component({
  selector: 'wn-daily-steps-page',
  imports: [ReactiveFormsModule, RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './daily-steps-page.html',
  styleUrl: './daily-steps-page.scss',
})
export class DailyStepsPage {
  private readonly api = inject(ActivityApiService);
  private readonly user = inject(CurrentUserService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly today = toIsoDate(new Date());
  /** Resume deja enregistre pour la date choisie : on le modifie au lieu d'en creer un second. */
  protected readonly existing = signal<DailySummary | null>(null);
  protected readonly loadingDay = signal(false);
  protected readonly saving = signal(false);
  protected readonly submitError = signal<string | null>(null);

  protected readonly form = this.fb.group(
    {
      date: [this.today, [Validators.required, notInFuture]],
      steps: [null as number | null, [Validators.required, WHOLE_NUMBER, Validators.max(100_000)]],
      activeMinutes: [null as number | null, [WHOLE_NUMBER, Validators.max(MINUTES_PER_DAY)]],
      sedentaryMinutes: [null as number | null, [WHOLE_NUMBER, Validators.max(MINUTES_PER_DAY)]],
      distanceKm: [null as number | null, [Validators.min(0), Validators.max(100)]],
    },
    { validators: atMostOneDay },
  );

  constructor() {
    const date = this.form.controls.date;
    date.valueChanges
      .pipe(
        startWith(date.value),
        tap(() => this.loadingDay.set(true)),
        switchMap((day) => (date.valid ? this.findDay(day) : of(null))),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((summary) => this.showDay(summary));
  }

  protected showError(name: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty);
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.loadingDay() || this.saving()) return;

    const value = this.form.getRawValue();
    const request = {
      userId: this.user.userId(),
      date: value.date,
      steps: value.steps!,
      activeMinutes: value.activeMinutes,
      sedentaryMinutes: value.sedentaryMinutes,
      distanceMeters: value.distanceKm != null ? Math.round(value.distanceKm * 1000) : null,
      source: 'MANUAL' as const,
    };
    const existing = this.existing();
    this.saving.set(true);
    this.submitError.set(null);

    (existing ? this.api.updateDailySummary(existing.id, request) : this.api.createDailySummary(request))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => this.router.navigate(['/activite'], { queryParams: { pas: value.date } }),
        error: (err: HttpErrorResponse) => {
          this.saving.set(false);
          this.submitError.set(toMessage(err));
        },
      });
  }

  /** En cas de panne : pas de pre-remplissage. Le serveur refuse de toute facon un doublon (409). */
  private findDay(day: string): Observable<DailySummary | null> {
    return this.api.dailySummaries(this.user.userId(), day, day).pipe(
      map((list) => list[0] ?? null),
      catchError(() => of(null)),
    );
  }

  private showDay(summary: DailySummary | null): void {
    // Les valeurs d'une autre journee ne doivent pas rester ; celles que le senior vient de taper, si.
    if (summary || this.existing()) {
      this.form.patchValue(
        {
          steps: summary?.steps ?? null,
          // MS2 enregistre 0 quand le champ est laisse vide
          activeMinutes: summary?.activeMinutes || null,
          sedentaryMinutes: summary?.sedentaryMinutes || null,
          distanceKm: summary?.distanceMeters ? summary.distanceMeters / 1000 : null,
        },
      );
    }
    this.existing.set(summary);
    this.loadingDay.set(false);
  }
}

function notInFuture(control: AbstractControl<string>): ValidationErrors | null {
  return control.value && control.value > toIsoDate(new Date()) ? { future: true } : null;
}

function atMostOneDay(group: AbstractControl): ValidationErrors | null {
  const { activeMinutes, sedentaryMinutes } = group.value as Record<string, number | null>;
  return (activeMinutes ?? 0) + (sedentaryMinutes ?? 0) > MINUTES_PER_DAY ? { tooLong: true } : null;
}

function toMessage(err: HttpErrorResponse): string {
  if (err.status === 409) return 'Vos pas sont déjà enregistrés pour ce jour. Rechargez la page pour les corriger.';
  if (err.status === 0 || err.status >= 500) {
    return "Le service Activité ne répond pas. Vérifiez qu'il est lancé, puis réessayez.";
  }
  const body = err.error as Partial<ApiError> | null;
  if (body?.fieldErrors && Object.keys(body.fieldErrors).length) return Object.values(body.fieldErrors).join(' ');
  return body?.message ?? "Vos pas n'ont pas pu être enregistrés.";
}
