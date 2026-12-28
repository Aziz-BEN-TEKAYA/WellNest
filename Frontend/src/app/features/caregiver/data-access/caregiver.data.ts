import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { deName } from '../../../shared/utils/french';

/** Categories de consentement de MS5 (DataCategory). */
export type DataCategory =
  | 'PHYSICAL_ACTIVITY'
  | 'HEALTH_PROFILE'
  | 'SLEEP_WELLNESS'
  | 'NUTRITION'
  | 'HOME_SAFETY'
  | 'SOCIAL_ACTIVITY';

export type ContactType = 'FAMILY' | 'FRIEND' | 'NEIGHBOR' | 'PROFESSIONAL' | 'OTHER';

/** Colonnes du tableau « Ce que mes proches peuvent voir », dans l'ordre affiche. */
export const SHARED_CATEGORIES: { category: DataCategory; label: string }[] = [
  { category: 'PHYSICAL_ACTIVITY', label: 'Activité' },
  { category: 'HEALTH_PROFILE', label: 'Santé' },
  { category: 'SLEEP_WELLNESS', label: 'Sommeil' },
  { category: 'NUTRITION', label: 'Repas' },
  { category: 'HOME_SAFETY', label: 'Maison' },
];

export const CONTACT_TYPES: { type: ContactType; label: string }[] = [
  { type: 'FAMILY', label: 'Famille' },
  { type: 'FRIEND', label: 'Ami ou amie' },
  { type: 'NEIGHBOR', label: 'Voisin ou voisine' },
  { type: 'PROFESSIONAL', label: 'Professionnel' },
  { type: 'OTHER', label: 'Autre' },
];

export interface Contact {
  id: number;
  name: string;
  relation: string;
  phone: string | null;
  email: string | null;
  caregiver: boolean;
  /** Un compte WellNest est lie : seul ce cas permet de partager des donnees. */
  hasAccount: boolean;
  color: 'blue' | 'sand' | 'lavender';
  /** Valeurs brutes, pour pre-remplir la modification. */
  firstName: string;
  lastName: string;
  relationLabel: string;
  contactType: ContactType;
}

export interface Invitation {
  id: number;
  title: string;
  details: string;
  message: string | null;
}

export interface Visit {
  id: number;
  contactName: string;
  day: number;
  month: string;
  title: string;
  details: string;
  /** Valeurs brutes, pour pre-remplir la modification. */
  date: string;
  time: string;
  location: string;
}

export type InteractionType = 'IN_PERSON' | 'PHONE_CALL' | 'VIDEO_CALL' | 'ACTIVITY';

export interface NewInteraction {
  interactionType: InteractionType;
  occurredAt: string;
  durationMinutes: number | null;
  notes: string;
}

export interface Exchange {
  contactName: string;
  what: string;
  when: string;
  /** Cree par une alerte d'un autre service (Kafka) et non saisi par le senior. */
  automatic: boolean;
}

export interface Permission {
  contactId: number;
  person: string;
  hasAccount: boolean;
  granted: Record<DataCategory, boolean>;
}

export interface ConsentChange {
  person: string;
  text: string;
  when: string;
}

export interface CaregiverData {
  contacts: Contact[];
  invitation: Invitation | null;
  visits: Visit[];
  /** Visites prevues deja commencees (14 derniers jours) : a marquer comme faites. */
  pastVisits: Visit[];
  exchanges: Exchange[];
  permissions: Permission[];
  history: ConsentChange[];
}

export interface NewContact {
  firstName: string;
  lastName: string;
  relationLabel: string;
  contactType: ContactType;
  caregiver: boolean;
  phone: string;
  email: string;
}

/** Reponses de MS5 (Caregiver & Social). */
interface ApiContact {
  id: number;
  firstName: string;
  lastName: string;
  relationLabel: string | null;
  contactType: ContactType;
  caregiver: boolean;
  phone: string | null;
  email: string | null;
  linkedUserId: string | null;
  active: boolean;
}

interface ApiPermission {
  category: DataCategory;
  granted: boolean;
}

interface ApiVisit {
  id: number;
  contactName: string;
  title: string;
  scheduledStart: string;
  scheduledEnd?: string | null;
  location: string | null;
  notes?: string | null;
  status: 'PLANNED' | 'COMPLETED' | 'CANCELLED';
}

interface ApiInteraction {
  contactName: string;
  interactionType: InteractionType;
  occurredAt: string;
  durationMinutes: number | null;
  notes: string | null;
  source: string;
}

interface ApiConsent {
  category: DataCategory;
  action: 'GRANTED' | 'REVOKED';
  occurredAt: string;
}

interface ApiParticipation {
  id: number;
  activityTitle: string;
  activityStart: string;
  activityLocation: string | null;
  organizerName: string;
  message: string | null;
}

/** Tout ce qui concerne un contact, lu en une fois. */
export interface ContactBundle {
  contact: ApiContact;
  permissions: ApiPermission[];
  visits: ApiVisit[];
  interactions: ApiInteraction[];
  history: ApiConsent[];
}

export const INTERACTION_LABELS: Record<InteractionType, string> = {
  IN_PERSON: 'Rencontre',
  PHONE_CALL: 'Appel',
  VIDEO_CALL: 'Appel vidéo',
  ACTIVITY: 'Activité ensemble',
};

const COLORS: Contact['color'][] = ['blue', 'sand', 'lavender'];

export interface ActivityHub {
  lovedByMyCircle: { activityType: string; relativesCount: number; averageRating: number }[];
  suggestions: string[];
}

/**
 * Donnees « Mes proches » servies par MS5 Caregiver & Social (/api/contacts, /api/visits,
 * /api/participations). MS5 identifie le senior par son token : aucun userId dans les URL.
 * Ces ecrans sont reserves au senior (role RETIREE).
 */
@Injectable({ providedIn: 'root' })
export class CaregiverDataService {
  private readonly http = inject(HttpClient);
  private readonly api = `${inject(APP_CONFIG).apiBaseUrl}/api`;

  load(): Observable<CaregiverData> {
    const bundles = this.http.get<ApiContact[]>(`${this.api}/contacts`).pipe(
      switchMap((contacts) => (contacts.length ? forkJoin(contacts.map((c) => this.bundle(c))) : of([]))),
    );
    const invitations = this.http.get<ApiParticipation[]>(`${this.api}/participations/mine`, {
      params: { origin: 'INVITATION', status: 'PENDING' },
    });
    return forkJoin([bundles, invitations]).pipe(map(([b, i]) => toCaregiverData(b, i, new Date())));
  }

  addContact(c: NewContact): Observable<unknown> {
    return this.http.post(`${this.api}/contacts`, {
      ...c,
      relationLabel: c.relationLabel || null,
      phone: c.phone || null,
      email: c.email || null,
    });
  }

  /** Hub d'activites (A6). Le senior est identifie par le token. */
  loadHub(): Observable<ActivityHub> {
    return this.http.get<ActivityHub>(`${this.api}/ms5/hub`);
  }

  updateContact(id: number, c: NewContact): Observable<unknown> {
    return this.http.put(`${this.api}/contacts/${id}`, {
      ...c,
      relationLabel: c.relationLabel || null,
      phone: c.phone || null,
      email: c.email || null,
    });
  }

  updateVisit(id: number, title: string, start: string, location: string): Observable<unknown> {
    return this.http.put(`${this.api}/visits/${id}`, { title, scheduledStart: start, location: location || null });
  }

  /** Visite effectuee : MS5 cree aussi l'echange correspondant. */
  completeVisit(id: number): Observable<unknown> {
    return this.http.patch(`${this.api}/visits/${id}/complete`, {});
  }

  addInteraction(contactId: number, x: NewInteraction): Observable<unknown> {
    return this.http.post(`${this.api}/contacts/${contactId}/interactions`, { ...x, notes: x.notes || null });
  }

  deactivateContact(id: number): Observable<unknown> {
    return this.http.patch(`${this.api}/contacts/${id}/deactivate`, {});
  }

  setPermission(contactId: number, category: DataCategory, granted: boolean): Observable<unknown> {
    return this.http.put(`${this.api}/contacts/${contactId}/permissions/${category}`, { granted });
  }

  addVisit(contactId: number, title: string, start: string): Observable<unknown> {
    return this.http.post(`${this.api}/contacts/${contactId}/visits`, { title, scheduledStart: start });
  }

  cancelVisit(id: number): Observable<unknown> {
    return this.http.patch(`${this.api}/visits/${id}/cancel`, {});
  }

  answerInvitation(id: number, accept: boolean): Observable<unknown> {
    return this.http.patch(`${this.api}/participations/${id}/${accept ? 'accept' : 'reject'}`, {});
  }

  private bundle(contact: ApiContact): Observable<ContactBundle> {
    const base = `${this.api}/contacts/${contact.id}`;
    return forkJoin({
      contact: of(contact),
      permissions: this.http.get<ApiPermission[]>(`${base}/permissions`),
      visits: this.http.get<ApiVisit[]>(`${base}/visits`),
      interactions: this.http.get<ApiInteraction[]>(`${base}/interactions`),
      history: this.http.get<ApiConsent[]>(`${base}/consent-history`),
    });
  }
}

/** Conversion des reponses MS5 vers ce qu'affiche la page (exportee pour les tests). */
export function toCaregiverData(bundles: ContactBundle[], invitations: ApiParticipation[], now: Date): CaregiverData {
  const contacts: Contact[] = bundles.map(({ contact: c }, i) => ({
    id: c.id,
    name: c.firstName,
    relation: c.relationLabel || CONTACT_TYPES.find((t) => t.type === c.contactType)?.label || '',
    phone: c.phone,
    email: c.email,
    caregiver: c.caregiver,
    hasAccount: !!c.linkedUserId,
    color: COLORS[i % COLORS.length],
    firstName: c.firstName,
    lastName: c.lastName,
    relationLabel: c.relationLabel ?? '',
    contactType: c.contactType,
  }));

  const toVisit = (v: ApiVisit): Visit => {
    const d = new Date(v.scheduledStart);
    return {
      id: v.id,
      contactName: v.contactName,
      day: d.getDate(),
      month: d.toLocaleDateString('fr-FR', { month: 'short' }),
      title: v.title,
      details: [capitalize(dayTime(d)), v.location].filter(Boolean).join(', '),
      date: v.scheduledStart.slice(0, 10),
      time: v.scheduledStart.slice(11, 16),
      location: v.location ?? '',
    };
  };
  const planned = bundles.flatMap((b) => b.visits).filter((v) => v.status === 'PLANNED');
  const twoWeeksAgo = new Date(now.getTime() - 14 * 86_400_000);
  const pastVisits = planned
    .filter((v) => new Date(v.scheduledStart) <= now && new Date(v.scheduledStart) >= twoWeeksAgo)
    .sort((a, b) => b.scheduledStart.localeCompare(a.scheduledStart))
    .map(toVisit);

  const visits = bundles
    .flatMap((b) => b.visits)
    .filter((v) => v.status === 'PLANNED' && new Date(v.scheduledStart) >= startOfDay(now))
    .sort((a, b) => a.scheduledStart.localeCompare(b.scheduledStart))
    .map(toVisit);

  const exchanges = bundles
    .flatMap((b) => b.interactions)
    .sort((a, b) => b.occurredAt.localeCompare(a.occurredAt))
    .slice(0, 5)
    .map((x) => ({
      contactName: x.contactName,
      what: [INTERACTION_LABELS[x.interactionType], x.notes].filter(Boolean).join(' : '),
      when: capitalize(dayTime(new Date(x.occurredAt))),
      automatic: x.source === 'ALERT',
    }));

  const permissions = bundles.map(({ contact: c, permissions: p }) => ({
    contactId: c.id,
    person: c.firstName,
    hasAccount: !!c.linkedUserId,
    granted: Object.fromEntries(
      SHARED_CATEGORIES.map(({ category }) => [category, p.some((x) => x.category === category && x.granted)]),
    ) as Record<DataCategory, boolean>,
  }));

  const history = bundles
    .flatMap((b) => b.history.map((h) => ({ person: b.contact.firstName, ...h })))
    .sort((a, b) => b.occurredAt.localeCompare(a.occurredAt))
    .slice(0, 5)
    .map((h) => ({
      person: h.person,
      text: `${h.action === 'GRANTED' ? 'peut voir' : 'ne voit plus'} : ${categoryLabel(h.category).toLowerCase()}`,
      when: capitalize(dayTime(new Date(h.occurredAt))),
    }));

  const first = invitations[0];
  const invitation = first
    ? {
        id: first.id,
        title: first.activityTitle,
        details: [
          capitalize(dayTime(new Date(first.activityStart))),
          first.activityLocation,
          `invitation ${deName(first.organizerName)}`,
        ]
          .filter(Boolean)
          .join(', '),
        message: first.message,
      }
    : null;

  return { contacts, invitation, visits, pastVisits, exchanges, permissions, history };
}

function categoryLabel(c: DataCategory): string {
  return SHARED_CATEGORIES.find((x) => x.category === c)?.label ?? 'Sorties';
}

function startOfDay(d: Date): Date {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate());
}

function hour(d: Date): string {
  return `${d.getHours()} h${d.getMinutes() ? ' ' + String(d.getMinutes()).padStart(2, '0') : ''}`;
}

/** « samedi 28 décembre à 15 h ». */
function dayTime(d: Date): string {
  return `${d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' })} à ${hour(d)}`;
}

function capitalize(s: string): string {
  return s.charAt(0).toUpperCase() + s.slice(1);
}
