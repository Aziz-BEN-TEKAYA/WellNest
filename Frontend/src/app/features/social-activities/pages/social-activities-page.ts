import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { toIsoDate, addDays } from '../../../shared/utils/dates';
import { DateBadge, Icon, Notice, PageHeader } from '../../../shared/ui';
import {
  SocialAnalysis,
  ActivityCategory,
  ActivityType,
  ApiParticipation,
  CATEGORY_LABELS,
  HubActivity,
  SocialActivitiesDataService,
  SocialHub,
  TYPE_LABELS,
} from '../data-access/social-activities.data';

type PanelKind = 'participants' | 'invite' | 'review' | 'edit' | 'edit-review';
type Panel = { activityId: number; kind: PanelKind } | null;

/**
 * « Sorties et activites » : decouvrir les sorties, s'inscrire, en proposer, inviter ses proches
 * et donner son avis. Toutes les regles (qui peut faire quoi, places, dates) sont dans MS5 :
 * la page affiche les messages d'erreur de MS5 tels quels.
 */
@Component({
  selector: 'wn-social-activities-page',
  imports: [PageHeader, Notice, DateBadge, Icon, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './social-activities-page.html',
  styleUrl: './social-activities-page.scss',
})
export class SocialActivitiesPage {
  private readonly service = inject(SocialActivitiesDataService);
  private readonly auth = inject(AuthService);

  protected readonly categories = Object.entries(CATEGORY_LABELS) as [ActivityCategory, string][];
  protected readonly types = Object.entries(TYPE_LABELS) as [ActivityType, string][];
  protected readonly stars = [1, 2, 3, 4, 5];
  protected readonly minDate = toIsoDate(addDays(new Date(), 1));

  /** Seul un(e) retraite(e) demande a participer ; un professionnel ne propose que des sorties ouvertes a tous. */
  protected readonly isRetiree = this.auth.hasRole('RETIREE');
  protected readonly isSpecialist = this.auth.hasRole('SPECIALIST');
  /** Un aidant invite la personne retraitee qu'il accompagne. */
  protected readonly followedUserId = this.auth.followedUserId();

  protected readonly hub = signal<SocialHub | null>(null);
  protected readonly loadError = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly creating = signal(false);
  protected readonly panel = signal<Panel>(null);
  protected readonly participants = signal<ApiParticipation[] | null>(null);
  protected readonly rating = signal(0);
  /** « Ma vie sociale » : analyse de participation de MS5 (retraite(e)s seulement). */
  protected readonly analysis = signal<SocialAnalysis | null>(null);
  protected readonly analysing = signal(false);

  /** Sorties du catalogue que je n'organise pas (les miennes ont leur propre rubrique). */
  protected readonly catalog = computed(() => (this.hub()?.upcoming ?? []).filter((a) => !a.iOrganize));

  constructor() {
    this.reload();
    if (this.isRetiree) {
      this.service.analysis().subscribe((a) => this.analysis.set(a));
    }
  }

  protected recompute(): void {
    this.analysing.set(true);
    this.service.recomputeAnalysis().subscribe({
      next: (a) => {
        this.analysis.set(a);
        this.analysing.set(false);
      },
      error: () => {
        this.analysing.set(false);
        this.message.set('Le calcul n’a pas pu être fait. Réessayez plus tard.');
      },
    });
  }

  protected reload(): void {
    this.service.load(this.auth.userId(), this.isRetiree).subscribe({
      next: (hub) => {
        this.hub.set(hub);
        this.loadError.set(null);
      },
      error: (e: HttpErrorResponse) =>
        this.loadError.set(
          e.status === 403
            ? 'Les sorties sont réservées aux retraité(e)s, aux proches aidants et aux professionnels.'
            : 'Le service des sorties ne répond pas. Réessayez plus tard.',
        ),
    });
  }

  // ---------------------------------------------------------------- participer

  protected join(a: HubActivity): void {
    this.run(this.service.join(a.id), `Demande envoyée pour « ${a.title} ». L'organisateur va vous répondre.`);
  }

  protected withdraw(a: HubActivity): void {
    if (!a.mine || !confirm(`Annuler votre participation à « ${a.title} » ?`)) return;
    this.run(this.service.cancelParticipation(a.mine.id), 'Votre participation est annulée.');
  }

  protected answerInvitation(id: number, accept: boolean): void {
    this.run(this.service.answer(id, accept), accept ? 'Vous participez. Bonne sortie !' : 'Invitation déclinée.');
  }

  // ---------------------------------------------------------------- organiser

  protected toggleCreate(): void {
    this.creating.update((v) => !v);
    this.formError.set(null);
  }

  protected create(form: HTMLFormElement): void {
    const f = (name: string) => (form.elements.namedItem(name) as HTMLInputElement).value.trim();
    const title = f('title');
    const [date, start, end] = [f('date'), f('start'), f('end')];
    if (!title || !date || !start || !end) {
      this.formError.set('Indiquez au moins le titre, le jour et les heures de début et de fin.');
      return;
    }
    if (end <= start) {
      this.formError.set('L’heure de fin doit être après l’heure de début.');
      return;
    }
    this.formError.set(null);
    const visibility = this.isSpecialist ? 'CATALOG' : (f('visibility') as 'CATALOG' | 'INVITATION_ONLY');
    this.run(
      this.service.create({
        title,
        description: f('description'),
        category: f('category') as ActivityCategory,
        type: f('type') as ActivityType,
        visibility,
        location: f('location'),
        city: f('city'),
        date,
        start,
        end,
        maxCapacity: Number(f('maxCapacity')) || 10,
      }),
      `« ${title} » est proposée.${visibility === 'INVITATION_ONLY' ? ' Invitez maintenant vos proches.' : ''}`,
      () => {
        form.reset();
        this.creating.set(false);
      },
      true,
    );
  }

  protected cancelActivity(a: HubActivity): void {
    if (!confirm(`Annuler la sortie « ${a.title} » ? Les participants ne pourront plus venir.`)) return;
    this.run(this.service.cancelActivity(a.id), `« ${a.title} » est annulée.`);
  }

  protected togglePanel(a: HubActivity, kind: PanelKind): void {
    const open = this.panel();
    if (open?.activityId === a.id && open.kind === kind) {
      this.panel.set(null);
      return;
    }
    this.panel.set({ activityId: a.id, kind });
    this.participants.set(null);
    this.formError.set(null);
    this.rating.set(kind === 'edit-review' ? (a.myReview?.rating ?? 0) : 0);
    if (kind === 'participants') {
      this.service.participants(a.id).subscribe({
        next: (list) => this.participants.set(list.filter((p) => p.status === 'PENDING' || p.status === 'ACCEPTED')),
        error: (e) => this.fail(e),
      });
    }
  }

  protected isOpen(a: HubActivity, kind: string): boolean {
    const open = this.panel();
    return open?.activityId === a.id && open.kind === kind;
  }

  protected answerRequest(a: HubActivity, p: ApiParticipation, accept: boolean): void {
    this.run(this.service.answer(p.id, accept), accept ? `${p.participantName} participera.` : 'Demande refusée.', () =>
      this.togglePanel(a, 'participants'),
    );
  }

  protected invite(a: HubActivity, select?: HTMLSelectElement): void {
    if (this.followedUserId && !this.isRetiree) {
      this.run(this.service.invite(a.id, { inviteeUserId: this.followedUserId }), 'Invitation envoyée à la personne que vous accompagnez.');
      return;
    }
    const contactId = Number(select?.value);
    if (!contactId) {
      this.message.set('Choisissez le proche à inviter.');
      return;
    }
    const name = select?.selectedOptions[0]?.textContent?.trim() ?? 'votre proche';
    this.run(this.service.invite(a.id, { contactId }), `Invitation envoyée à ${name}.`);
  }

  // ---------------------------------------------------------------- avis

  protected sendReview(a: HubActivity, comment: string): void {
    if (!this.rating()) {
      this.message.set('Choisissez une note de 1 à 5 étoiles.');
      return;
    }
    this.run(this.service.review(a.id, this.rating(), comment.trim()), 'Merci pour votre avis !');
  }

  /** Modifier mon avis (PUT /reviews/{id}) ou le retirer (DELETE). */
  protected updateReview(a: HubActivity, comment: string): void {
    if (!a.myReview || !this.rating()) {
      this.message.set('Choisissez une note de 1 à 5 étoiles.');
      return;
    }
    this.run(this.service.updateReview(a.myReview.id, this.rating(), comment.trim()), 'Votre avis est modifié.');
  }

  protected deleteReview(a: HubActivity): void {
    if (!a.myReview || !confirm(`Retirer votre avis sur « ${a.title} » ?`)) return;
    this.run(this.service.deleteReview(a.myReview.id), 'Votre avis est retiré.');
  }

  // ---------------------------------------------------------------- modifier une sortie que j'organise

  protected saveEdit(a: HubActivity, form: HTMLFormElement): void {
    const f = (name: string) => (form.elements.namedItem(name) as HTMLInputElement).value.trim();
    const changes = {
      title: f('title'),
      description: f('description'),
      location: f('location'),
      city: f('city'),
      date: f('date'),
      start: f('start'),
      end: f('end'),
      maxCapacity: Number(f('capacity')),
    };
    if (!changes.title || !changes.date || !changes.start || !changes.end) {
      this.formError.set('Indiquez le titre, la date et les horaires.');
      return;
    }
    if (changes.end <= changes.start) {
      this.formError.set('L’heure de fin doit être après l’heure de début.');
      return;
    }
    if (!(changes.maxCapacity >= Math.max(1, a.accepted))) {
      this.formError.set(`Prévoyez au moins ${Math.max(1, a.accepted)} place(s) : des personnes sont déjà inscrites.`);
      return;
    }
    this.formError.set(null);
    this.run(this.service.update(a.raw, changes), `« ${changes.title} » est modifiée.`, undefined, true);
  }

  protected timeOf(iso: string): string {
    return iso.slice(11, 16);
  }

  // ---------------------------------------------------------------- outils

  private run(action: Observable<unknown>, ok: string, after?: () => void, inForm = false): void {
    this.busy.set(true);
    action.subscribe({
      next: () => {
        this.busy.set(false);
        this.message.set(ok);
        this.panel.set(null);
        after?.();
        this.reload();
      },
      error: (e: HttpErrorResponse) => this.fail(e, inForm),
    });
  }

  private fail(e: HttpErrorResponse, inForm = false): void {
    this.busy.set(false);
    const detail: unknown = e.error?.message ?? e.error?.detail;
    const text =
      (e.status === 400 || e.status === 403 || e.status === 409) && typeof detail === 'string'
        ? detail
        : 'Le service des sorties ne répond pas. Réessayez plus tard.';
    (inForm ? this.formError : this.message).set(text);
  }
}
