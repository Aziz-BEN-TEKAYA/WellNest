import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { DateBadge, Icon, Notice, PageHeader } from '../../../shared/ui';
import { deName } from '../../../shared/utils/french';
import {
  ActivityHub,
  CONTACT_TYPES,
  CaregiverData,
  CaregiverDataService,
  ContactType,
  DataCategory,
  INTERACTION_LABELS,
  InteractionType,
  Permission,
  SHARED_CATEGORIES,
} from '../data-access/caregiver.data';

/**
 * Maquettes 10 et 11 : « Mes proches » (contacts, invitation, visites, autorisations de partage),
 * servie par MS5 Caregiver & Social. Reservee au senior : c'est lui qui decide qui voit quoi.
 */
@Component({
  selector: 'wn-caregiver-page',
  imports: [PageHeader, Notice, DateBadge, Icon, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './caregiver-page.html',
  styleUrl: './caregiver-page.scss',
})
export class CaregiverPage {
  private readonly service = inject(CaregiverDataService);
  /** Un aidant ou un specialiste n'a pas acces au carnet du senior (MS5 repond 403). */
  protected readonly isSenior = inject(AuthService).hasRole('RETIREE');

  protected readonly data = signal<CaregiverData | null>(null);
  protected readonly hub = signal<ActivityHub | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly openForm = signal<'contact' | 'visit' | 'exchange' | null>(null);
  /** Contact ou visite en cours de modification (un seul a la fois). */
  protected readonly editingContact = signal<number | null>(null);
  protected readonly editingVisit = signal<number | null>(null);
  protected readonly interactionTypes = Object.entries(INTERACTION_LABELS) as [InteractionType, string][];
  protected readonly nowLocal = new Date(Date.now() - new Date().getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
  protected readonly editPermissions = signal(false);
  protected readonly busy = signal(false);

  protected readonly categories = SHARED_CATEGORIES;
  protected readonly contactTypes = CONTACT_TYPES;

  constructor() {
    if (this.isSenior) {
      this.reload();
    }
  }

  protected toggle(form: 'contact' | 'visit' | 'exchange'): void {
    this.formError.set(null);
    this.editingContact.set(null);
    this.editingVisit.set(null);
    this.openForm.set(this.openForm() === form ? null : form);
  }

  protected saveContact(form: HTMLFormElement, id?: number): void {
    const value = (name: string) => this.field(form, name).value.trim();
    const firstName = value('firstName');
    const lastName = value('lastName');
    const phone = value('phone');
    const email = value('email');
    if (!firstName || !lastName) {
      this.formError.set('Indiquez le prénom et le nom de votre proche.');
      return;
    }
    if (!phone && !email) {
      this.formError.set('Indiquez un numéro de téléphone ou une adresse e-mail.');
      return;
    }
    const contact = {
      firstName,
      lastName,
      relationLabel: value('relation'),
      contactType: value('type') as ContactType,
      caregiver: this.field(form, 'caregiver').checked,
      phone,
      email,
    };
    if (id) {
      this.run(this.service.updateContact(id, contact), `Les coordonnées ${deName(firstName)} sont à jour.`, form);
    } else {
      this.run(this.service.addContact(contact), `${firstName} a été ajouté à vos proches.`, form);
    }
  }

  protected saveVisit(form: HTMLFormElement): void {
    const contactId = Number(this.field(form, 'contact').value);
    const date = this.field(form, 'date').value;
    const time = this.field(form, 'time').value || '15:00';
    const name = this.data()?.contacts.find((c) => c.id === contactId)?.name ?? '';
    const title = this.field(form, 'title').value.trim() || `Visite ${deName(name)}`;
    if (!contactId || !date) {
      this.formError.set(!contactId ? 'Choisissez qui vient vous voir.' : 'Choisissez la date de la visite.');
      return;
    }
    this.run(this.service.addVisit(contactId, title, `${date}T${time}:00`), 'Visite ajoutée.', form);
  }

  protected editContact(id: number | null): void {
    this.formError.set(null);
    this.openForm.set(null);
    this.editingVisit.set(null);
    this.editingContact.set(this.editingContact() === id ? null : id);
  }

  protected editVisit(id: number | null): void {
    this.formError.set(null);
    this.openForm.set(null);
    this.editingContact.set(null);
    this.editingVisit.set(this.editingVisit() === id ? null : id);
  }

  protected updateVisit(id: number, form: HTMLFormElement): void {
    const title = this.field(form, 'title').value.trim();
    const date = this.field(form, 'date').value;
    const time = this.field(form, 'time').value || '15:00';
    if (!title || !date) {
      this.formError.set(!title ? 'Indiquez un titre pour la visite.' : 'Choisissez la date de la visite.');
      return;
    }
    this.run(this.service.updateVisit(id, title, `${date}T${time}:00`, this.field(form, 'location').value.trim()), 'Visite modifiée.', form);
  }

  protected completeVisit(id: number, title: string): void {
    this.act(this.service.completeVisit(id), `« ${title} » est notée comme faite.`);
  }

  protected saveExchange(form: HTMLFormElement): void {
    const contactId = Number(this.field(form, 'contact').value);
    const occurredAt = this.field(form, 'when').value;
    const minutes = Number(this.field(form, 'minutes').value);
    if (!contactId || !occurredAt) {
      this.formError.set(!contactId ? 'Choisissez avec qui.' : 'Indiquez quand.');
      return;
    }
    if (occurredAt > this.nowLocal) {
      this.formError.set('Un échange se note une fois qu’il a eu lieu.');
      return;
    }
    this.run(
      this.service.addInteraction(contactId, {
        interactionType: this.field(form, 'type').value as InteractionType,
        occurredAt: occurredAt.length === 16 ? `${occurredAt}:00` : occurredAt,
        durationMinutes: minutes > 0 ? minutes : null,
        notes: this.field(form, 'notes').value.trim(),
      }),
      'Échange noté.',
      form,
    );
  }

  protected cancelVisit(id: number): void {
    this.act(this.service.cancelVisit(id), 'Visite annulée.');
  }

  protected removeContact(id: number, name: string): void {
    if (!confirm(`Retirer ${name} de vos proches ? Il ne verra plus rien de vos données.`)) {
      return;
    }
    this.act(this.service.deactivateContact(id), `${name} ne fait plus partie de vos proches.`);
  }

  protected answer(id: number, accept: boolean): void {
    this.act(
      this.service.answerInvitation(id, accept),
      accept ? 'Vous participez. Bonne sortie !' : "Vous avez décliné l'invitation.",
    );
  }

  protected setPermission(p: Permission, category: DataCategory, granted: boolean): void {
    const label = this.categories.find((c) => c.category === category)?.label.toLowerCase();
    this.act(
      this.service.setPermission(p.contactId, category, granted),
      granted ? `${p.person} peut maintenant voir : ${label}.` : `${p.person} ne voit plus : ${label}.`,
    );
  }

  private run(action: Observable<unknown>, ok: string, form: HTMLFormElement): void {
    this.formError.set(null);
    this.busy.set(true);
    action.subscribe({
      next: () => {
        form.reset();
        this.openForm.set(null);
        this.editingContact.set(null);
        this.editingVisit.set(null);
        this.done(ok);
      },
      error: (e) => this.fail(e, true),
    });
  }

  private act(action: Observable<unknown>, ok: string): void {
    this.busy.set(true);
    action.subscribe({ next: () => this.done(ok), error: (e) => this.fail(e) });
  }

  private done(ok: string): void {
    this.busy.set(false);
    this.message.set(ok);
    this.reload();
  }

  private reload(): void {
    // Le hub est un complement : s'il ne repond pas, le reste de la page s'affiche quand meme.
    this.service.loadHub().subscribe({ next: (h) => this.hub.set(h), error: () => this.hub.set(null) });
    this.service.load().subscribe({ next: (d) => this.data.set(d), error: (e) => this.fail(e) });
  }

  private field(form: HTMLFormElement, name: string): HTMLInputElement {
    return form.elements.namedItem(name) as HTMLInputElement;
  }

  /** Les messages de MS5 (409, 400) sont deja en francais : on les montre tels quels. */
  private fail(e: HttpErrorResponse, inForm = false): void {
    this.busy.set(false);
    const detail: unknown = e.error?.message ?? e.error?.detail;
    const text =
      e.status === 403
        ? 'Cette page est réservée à la personne retraitée.'
        : (e.status === 400 || e.status === 409) && typeof detail === 'string'
          ? detail
          : 'Le service Mes proches ne répond pas. Réessayez plus tard.';
    (inForm ? this.formError : this.message).set(text);
  }
}
