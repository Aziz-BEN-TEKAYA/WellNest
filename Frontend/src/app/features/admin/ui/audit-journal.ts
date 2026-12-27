import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { forkJoin } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { Icon } from '../../../shared/ui';

/** Ligne du journal de MS2 (entite AuditEntry, remplie par l'aspect Spring AOP AuditAspect). */
export interface AuditEntry {
  id: number;
  occurredAt: string;
  actor: string;
  action: string;
  resource: string;
  resourceId: number | null;
  success: boolean;
  error: string | null;
}

export interface ResourceActivity {
  resource: string;
  operations: number;
  failures: number;
}

const RESOURCES: Record<string, string> = {
  ActivitySession: 'une séance',
  DailySummary: 'les pas d’une journée',
  ActivityGoal: 'un objectif',
  ActivityRestriction: 'une consigne',
  MobilityAlert: 'une alerte de mobilité',
  SedentaryPeriod: 'un moment assis',
  ActivityType: 'un type d’activité',
  Category: 'une catégorie',
};

const RESOURCE_TITLES: Record<string, string> = {
  ActivitySession: 'Séances',
  DailySummary: 'Pas du jour',
  ActivityGoal: 'Objectifs',
  ActivityRestriction: 'Consignes',
  MobilityAlert: 'Alertes de mobilité',
  SedentaryPeriod: 'Moments assis',
  ActivityType: 'Types d’activité',
  Category: 'Catégories',
};

/** createSession -> « a ajouté une séance », giveFeedback -> « a donné son avis sur une séance ». */
export function describeAudit(e: Pick<AuditEntry, 'action' | 'resource'>): string {
  const what = RESOURCES[e.resource] ?? e.resource;
  const verb =
    e.action === 'giveFeedback' ? 'a donné son avis sur'
    : e.action === 'changeStatus' ? 'a changé le statut d’'
    : e.action.startsWith('create') ? 'a ajouté'
    : e.action.startsWith('update') ? 'a modifié'
    : e.action.startsWith('delete') ? 'a supprimé'
    : e.action.startsWith('unassign') ? 'a retiré une association sur'
    : e.action.startsWith('assign') ? 'a associé'
    : `${e.action} :`;
  return verb.endsWith('’') ? `${verb}${what.replace(/^une? /, '')}` : `${verb} ${what}`;
}

/**
 * Journal des operations du service Activite : preuve visible de l'AOP (AuditAspect).
 * Charge a la demande (bouton) : l'endpoint /audit est reserve a l'administrateur.
 */
@Component({
  selector: 'wn-audit-journal',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="wn-card journal" aria-labelledby="audit-title">
      <div class="head">
        <h2 id="audit-title"><wn-icon name="shield" /> Journal des opérations (Activité)</h2>
        <button type="button" class="wn-btn wn-btn--outline" [attr.aria-expanded]="open()" (click)="toggle()">
          {{ open() ? 'Masquer' : 'Afficher le journal' }}
        </button>
      </div>
      <p class="wn-small wn-muted">Chaque ajout, modification ou suppression dans le service Activité est enregistré automatiquement, réussi ou non. « Non identifié » : le service tourne sans contrôle des connexions.</p>
      @if (open()) {
        @if (error()) {
          <p class="wn-small error" role="alert">{{ error() }}</p>
        } @else if (!entries()) {
          <p class="wn-small wn-muted" role="status">Chargement du journal…</p>
        } @else {
          <ul class="stats" aria-label="Opérations par type">
            @for (s of stats(); track s.resource) {
              <li><strong>{{ title(s.resource) }}</strong> {{ s.operations }} opération{{ s.operations > 1 ? 's' : '' }}@if (s.failures) {<span class="fail"> · {{ s.failures }} échec{{ s.failures > 1 ? 's' : '' }}</span>}</li>
            }
          </ul>
          <table class="wn-table">
            <caption class="wn-visually-hidden">20 dernières opérations</caption>
            <thead><tr><th scope="col">Quand</th><th scope="col">Qui</th><th scope="col">Quoi</th><th scope="col">Résultat</th></tr></thead>
            <tbody>
              @for (e of entries(); track e.id) {
                <tr>
                  <td class="wn-muted">{{ when(e.occurredAt) }}</td>
                  <td>{{ who(e.actor) }}</td>
                  <td>{{ describe(e) }}@if (e.resourceId) {<span class="wn-muted">&nbsp;n°&nbsp;{{ e.resourceId }}</span>}</td>
                  <td>
                    @if (e.success) { <span class="ok">Réussi</span> } @else { <span class="fail" [attr.title]="e.error">Échec</span> }
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="4" class="wn-muted">Aucune opération enregistrée.</td></tr>
              }
            </tbody>
          </table>
        }
      }
    </section>
  `,
  styles: `
    .journal { margin-top: 1.25rem; }
    .head { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: .75rem; }
    h2 { display: flex; align-items: center; gap: .5rem; margin: 0; }
    .stats { list-style: none; padding: 0; margin: .8rem 0; display: flex; flex-wrap: wrap; gap: .5rem; }
    .stats li { padding: .35rem .7rem; border-radius: 999px; background: var(--wn-surface-alt); font-size: .85rem; }
    .ok { color: var(--wn-success-text); font-weight: 700; }
    .fail { color: var(--wn-warning-text); font-weight: 700; }
    .error { color: var(--wn-warning-text); background: var(--wn-warning-bg); padding: .6rem .9rem; border-radius: var(--wn-radius); }
  `,
})
export class AuditJournal {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(APP_CONFIG).apiBaseUrl}/api/v1/activity/audit`;

  /** Identifiant Keycloak -> nom affiche (les retraite(e)s connus de la page). */
  readonly names = input<Record<string, string>>({});

  protected readonly open = signal(false);
  protected readonly entries = signal<AuditEntry[] | null>(null);
  protected readonly stats = signal<ResourceActivity[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly describe = describeAudit;

  protected toggle(): void {
    this.open.update((v) => !v);
    if (this.open()) this.load();
  }

  private load(): void {
    this.error.set(null);
    this.entries.set(null);
    forkJoin({
      entries: this.http.get<AuditEntry[]>(this.url, { params: { limit: 20 } }),
      stats: this.http.get<ResourceActivity[]>(`${this.url}/stats`),
    }).subscribe({
      next: ({ entries, stats }) => {
        this.entries.set(entries);
        this.stats.set([...stats].sort((a, b) => b.operations - a.operations));
      },
      error: (e: HttpErrorResponse) =>
        this.error.set(
          e.status === 403
            ? 'Le journal est réservé à l’administrateur.'
            : 'Le service Activité ne répond pas. Vérifiez qu’il est lancé (port 8082).',
        ),
    });
  }

  protected title(resource: string): string {
    return RESOURCE_TITLES[resource] ?? resource;
  }

  protected who(actor: string): string {
    if (actor === 'tache-planifiee') return 'Tâche planifiée';
    if (actor === 'anonyme') return 'Non identifié';
    return this.names()[actor] ?? 'Autre compte';
  }

  protected when(iso: string): string {
    return new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }).format(new Date(iso));
  }
}
