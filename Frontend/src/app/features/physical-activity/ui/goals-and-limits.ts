import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { FrNumberPipe } from '../../../shared/pipes/fr-number.pipe';
import { Icon, ViewerTextPipe } from '../../../shared/ui';
import { toIsoDate } from '../../../shared/utils/dates';
import { ActivityApiService } from '../data-access/activity-api.service';
import { ActivityGoal, ActivityRestriction, ApiError, Category, GoalType, IntensityLevel } from '../data-access/activity.models';

interface GoalKind {
  type: GoalType;
  title: string;
  unit: string;
  choices: number[];
}

/** Les 3 objectifs possibles, chacun avec quelques valeurs a toucher (pas de saisie). */
export const GOAL_KINDS: GoalKind[] = [
  { type: 'DAILY_STEPS', title: 'Pas par jour', unit: 'pas', choices: [2000, 3000, 4000, 5000, 6000, 8000] },
  { type: 'WEEKLY_ACTIVE_MINUTES', title: 'Minutes actives par semaine', unit: 'min', choices: [60, 90, 120, 150, 200] },
  { type: 'SESSIONS_PER_WEEK', title: 'Activités par semaine', unit: 'fois', choices: [2, 3, 4, 5, 7] },
];

const INTENSITY: Record<IntensityLevel, string> = { LOW: 'doux', MODERATE: 'modéré', HIGH: 'soutenu' };

/** « Mes objectifs » et « Mes consignes » de la page Activite (MS2 : /goals et /restrictions). */
@Component({
  selector: 'wn-goals-and-limits',
  imports: [Icon, FrNumberPipe, ViewerTextPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="wn-card wn-section" aria-labelledby="goals-title">
      <h2 id="goals-title">{{ 'Mes objectifs' | viewerText }}</h2>
      @if (message()) {
        <p class="wn-small message" role="status">{{ message() }}</p>
      }
      <ul class="goals">
        @for (k of kinds; track k.type) {
          <li>
            <div class="goal-head">
              <div>
                <h3>{{ k.title }}</h3>
                <p class="wn-small wn-muted">
                  @if (goalOf(k.type); as g) { Objectif : <strong>{{ g.targetValue | frNumber }} {{ k.unit }}</strong> } @else { Pas d’objectif }
                </p>
              </div>
              @if (editing() !== k.type) {
                <button type="button" class="wn-write wn-btn wn-btn--outline wn-btn--small" (click)="editing.set(k.type)">
                  {{ goalOf(k.type) ? 'Changer' : 'Fixer un objectif' }}
                </button>
              }
            </div>
            @if (editing() === k.type) {
              <div class="wn-write edit">
                <div class="wn-choices" role="group" [attr.aria-label]="k.title">
                  @for (v of k.choices; track v) {
                    <button type="button" class="wn-choice" [disabled]="busy()" [attr.aria-pressed]="goalOf(k.type)?.targetValue === v"
                            (click)="saveGoal(k.type, v)">{{ v | frNumber }} {{ k.unit }}</button>
                  }
                </div>
                <div class="actions">
                  @if (goalOf(k.type); as g) {
                    <button type="button" class="wn-btn wn-btn--outline wn-btn--small" [disabled]="busy()" (click)="stopGoal(g)">Arrêter cet objectif</button>
                  }
                  <button type="button" class="wn-btn wn-btn--outline wn-btn--small" (click)="editing.set(null)">Fermer</button>
                </div>
              </div>
            }
          </li>
        }
      </ul>
    </section>

    <section class="wn-card wn-section" aria-labelledby="limits-title">
      <div class="goal-head">
        <h2 id="limits-title">{{ 'Mes consignes' | viewerText }}</h2>
        @if (!addingLimit()) {
          <button type="button" class="wn-write wn-btn wn-btn--outline wn-btn--small" (click)="openLimitForm()"><wn-icon name="plus" /> Ajouter</button>
        }
      </div>
      <p class="wn-small wn-muted">Les idées d’activités tiennent compte de ces consignes.</p>

      @if (addingLimit()) {
        <form class="wn-write limit-form" (submit)="$event.preventDefault(); saveLimit()">
          <fieldset>
            <legend>Effort maximum</legend>
            <div class="wn-choices">
              @for (i of intensities; track i.label) {
                <button type="button" class="wn-choice" [attr.aria-pressed]="maxIntensity() === i.value" (click)="maxIntensity.set(i.value)">{{ i.label }}</button>
              }
            </div>
          </fieldset>
          @if (categories().length) {
            <fieldset>
              <legend>Activités à éviter (facultatif)</legend>
              <div class="wn-choices">
                @for (c of categories(); track c.id) {
                  <button type="button" class="wn-choice" [attr.aria-pressed]="excluded().includes(c.id)" (click)="toggleCategory(c.id)">{{ c.name }}</button>
                }
              </div>
            </fieldset>
          }
          <label>Précision (facultatif)
            <input #note maxlength="1000" placeholder="Par exemple : pas de montée d’escaliers" (input)="notes.set(note.value)" />
          </label>
          @if (formError()) { <p class="form-error" role="alert">{{ formError() }}</p> }
          <div class="actions">
            <button type="submit" class="wn-btn wn-btn--small" [disabled]="busy()"><wn-icon name="check" /> Enregistrer</button>
            <button type="button" class="wn-btn wn-btn--outline wn-btn--small" (click)="addingLimit.set(false)">Annuler</button>
          </div>
        </form>
      }

      <ul class="wn-rows">
        @for (r of restrictions(); track r.id) {
          <li>
            <div class="grow">
              <h3>{{ describe(r) }}</h3>
              <p class="wn-small wn-muted">{{ r.origin === 'PROFESSIONAL' ? 'Consigne de votre médecin' : 'Votre consigne' }}{{ r.notes ? ' · ' + r.notes : '' }}</p>
            </div>
            @if (r.origin === 'PERSONAL') {
              <button type="button" class="wn-write wn-btn wn-btn--outline wn-btn--small" [attr.aria-expanded]="tuning() === r.id"
                      (click)="tune(r)">Activités à éviter</button>
              <button type="button" class="wn-write remove" [disabled]="busy()" (click)="removeLimit(r)" [attr.aria-label]="'Retirer la consigne ' + describe(r)">
                <wn-icon name="trash" />
              </button>
            }
          </li>
          @if (tuning() === r.id) {
            <li class="wn-write">
              <div class="grow">
                <p class="wn-small">Touchez une activité pour l’ajouter ou la retirer de cette consigne :</p>
                <div class="wn-choices" role="group" aria-label="Activités à éviter">
                  @for (c of categories(); track c.id) {
                    <button type="button" class="wn-choice" [disabled]="busy()" [attr.aria-pressed]="isExcluded(r, c.id)"
                            (click)="toggleExcluded(r, c.id)">{{ c.name }}</button>
                  }
                </div>
              </div>
            </li>
          }
        } @empty {
          <li class="wn-muted">Aucune consigne : toutes les activités douces vous sont proposées.</li>
        }
      </ul>
    </section>
  `,
  styles: `
    h2, h3 { margin: 0; }
    .goals { list-style: none; margin: 1rem 0 0; padding: 0; display: grid; gap: 1rem; }
    .goals li { padding-bottom: 1rem; border-bottom: 1px solid var(--wn-border); }
    .goals li:last-child { border-bottom: 0; padding-bottom: 0; }
    .goal-head { display: flex; justify-content: space-between; align-items: center; gap: 1rem; flex-wrap: wrap; }
    .goal-head p { margin: .2rem 0 0; }
    .edit, .limit-form { display: grid; gap: .8rem; margin-top: .8rem; }
    .actions { display: flex; flex-wrap: wrap; gap: .5rem; }
    fieldset { margin: 0; padding: 0; border: 0; min-width: 0; }
    legend, label { font-weight: 800; margin-bottom: .5rem; }
    label { display: grid; gap: .35rem; }
    input { min-height: 3rem; padding: .5rem .8rem; font: inherit; color: inherit; background: transparent;
            border: 2px solid var(--wn-border-strong); border-radius: var(--wn-radius); }
    .form-error, .message { margin: .5rem 0 0; padding: .6rem .9rem; border-radius: var(--wn-radius); }
    .form-error { color: var(--wn-warning-text); background: var(--wn-warning-bg); }
    .message { background: var(--wn-surface-alt); }
    .remove { display: grid; place-items: center; width: 2.6rem; height: 2.6rem; border: 0; border-radius: 50%;
              background: none; color: inherit; cursor: pointer; }
    .remove:hover { background: var(--wn-surface-alt); }
  `,
})
export class GoalsAndLimits {
  private readonly api = inject(ActivityApiService);
  private readonly user = inject(CurrentUserService);

  readonly goals = input.required<ActivityGoal[]>();
  readonly restrictions = input.required<ActivityRestriction[]>();
  /** Un objectif ou une consigne a change : la page recharge ses donnees. */
  readonly changed = output<void>();

  protected readonly kinds = GOAL_KINDS;
  protected readonly intensities: { value: IntensityLevel | null; label: string }[] = [
    { value: 'LOW', label: 'Effort doux seulement' },
    { value: 'MODERATE', label: 'Jusqu’à modéré' },
    { value: null, label: 'Pas de limite' },
  ];
  protected readonly editing = signal<GoalType | null>(null);
  protected readonly busy = signal(false);
  protected readonly message = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);

  protected readonly addingLimit = signal(false);
  protected readonly categories = signal<Category[]>([]);
  protected readonly maxIntensity = signal<IntensityLevel | null>('LOW');
  protected readonly excluded = signal<number[]>([]);
  protected readonly notes = signal('');

  private readonly byType = computed(() => new Map(this.goals().map((g) => [g.goalType, g])));

  protected goalOf(type: GoalType): ActivityGoal | undefined {
    return this.byType().get(type);
  }

  protected saveGoal(type: GoalType, targetValue: number): void {
    const existing = this.goalOf(type);
    if (existing?.targetValue === targetValue) return;
    const request = {
      userId: this.user.userId(),
      goalType: type,
      targetValue,
      startDate: existing?.startDate ?? toIsoDate(new Date()),
      endDate: existing?.endDate ?? null,
      active: true,
    };
    this.run(this.api.saveGoal(request, existing?.id), 'Objectif enregistré.', () => this.editing.set(null));
  }

  protected stopGoal(goal: ActivityGoal): void {
    if (!confirm('Arrêter cet objectif ?')) return;
    this.run(this.api.deleteGoal(goal.id), 'Objectif arrêté.', () => this.editing.set(null));
  }

  protected openLimitForm(): void {
    this.maxIntensity.set('LOW');
    this.excluded.set([]);
    this.notes.set('');
    this.formError.set(null);
    this.addingLimit.set(true);
    if (!this.categories().length) {
      this.api.categories().subscribe({ next: (c) => this.categories.set(c), error: () => this.categories.set([]) });
    }
  }

  protected toggleCategory(id: number): void {
    this.excluded.update((ids) => (ids.includes(id) ? ids.filter((x) => x !== id) : [...ids, id]));
  }

  protected saveLimit(): void {
    if (this.maxIntensity() === null && !this.excluded().length && !this.notes().trim()) {
      this.formError.set('Choisissez un effort maximum, une activité à éviter ou écrivez une précision.');
      return;
    }
    this.formError.set(null);
    const request = {
      userId: this.user.userId(),
      maxIntensity: this.maxIntensity(),
      origin: 'PERSONAL' as const,
      notes: this.notes().trim() || null,
      excludedCategoryIds: this.excluded(),
    };
    this.run(this.api.createRestriction(request), 'Consigne ajoutée.', () => this.addingLimit.set(false));
  }

  /** Consigne dont on regle les activites a eviter (PUT / DELETE excluded-categories). */
  protected readonly tuning = signal<number | null>(null);

  protected tune(r: ActivityRestriction): void {
    this.tuning.set(this.tuning() === r.id ? null : r.id);
    if (!this.categories().length) {
      this.api.categories().subscribe({ next: (c) => this.categories.set(c), error: () => this.categories.set([]) });
    }
  }

  protected isExcluded(r: ActivityRestriction, categoryId: number): boolean {
    return r.excludedCategories.some((c) => c.id === categoryId);
  }

  protected toggleExcluded(r: ActivityRestriction, categoryId: number): void {
    const exclude = !this.isExcluded(r, categoryId);
    const name = this.categories().find((c) => c.id === categoryId)?.name ?? 'Activité';
    this.run(this.api.excludeCategory(r.id, categoryId, exclude), exclude ? `${name} : à éviter.` : `${name} : de nouveau proposée.`);
  }

  protected removeLimit(r: ActivityRestriction): void {
    if (!confirm(`Retirer la consigne « ${this.describe(r)} » ?`)) return;
    this.run(this.api.deleteRestriction(r.id), 'Consigne retirée.');
  }

  protected describe(r: ActivityRestriction): string {
    const parts: string[] = [];
    if (r.maxIntensity) parts.push(`Effort ${INTENSITY[r.maxIntensity]} au maximum`);
    if (r.excludedCategories.length) parts.push(`Éviter : ${r.excludedCategories.map((c) => c.name.toLowerCase()).join(', ')}`);
    return parts.join(' · ') || 'Consigne';
  }

  private run(action: Observable<unknown>, ok: string, after?: () => void): void {
    this.busy.set(true);
    action.subscribe({
      next: () => {
        this.busy.set(false);
        this.message.set(ok);
        after?.();
        this.changed.emit();
      },
      error: (e: HttpErrorResponse) => {
        this.busy.set(false);
        const body = e.error as Partial<ApiError> | null;
        const msg =
          (body?.fieldErrors && Object.values(body.fieldErrors).join(' ')) ||
          body?.message ||
          'Le service Activité ne répond pas. Réessayez plus tard.';
        if (this.addingLimit()) this.formError.set(msg);
        else this.message.set(msg);
      },
    });
  }
}
