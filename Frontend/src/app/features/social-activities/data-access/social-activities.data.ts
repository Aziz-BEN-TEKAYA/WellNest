import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of, throwError } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { deName } from '../../../shared/utils/french';

/**
 * « Sorties et activites » : le hub d'activites sociales de MS5 Caregiver & Social (Hiba Ben Youssef).
 * MS5 identifie la personne par son jeton : aucun userId dans les URL.
 *   - /api/activities (catalogue a venir, passees, les miennes, creation, annulation)
 *   - /api/activities/{id}/participations et /invitations, /api/participations/{id}/accept|reject|cancel
 *   - /api/activities/{id}/reviews et /api/reviews/mine
 * Dates en heure de Tunis, sans fuseau : 2026-12-20T15:00:00.
 */

export type ActivityCategory =
  | 'SPORT_MOVEMENT' | 'CULTURE_ARTS' | 'CREATIVE_HOBBIES' | 'GAMES_ENTERTAINMENT' | 'FOOD_CONVIVIALITY'
  | 'OUTDOOR_NATURE' | 'LEARNING_DIGITAL' | 'WELLBEING_RELAXATION' | 'SOLIDARITY_VOLUNTEERING' | 'OTHER';
export type ActivityType = 'OUTING' | 'WORKSHOP' | 'GATHERING' | 'TALK' | 'EVENT' | 'ONLINE_MEETING' | 'OTHER';
export type ActivityVisibility = 'CATALOG' | 'INVITATION_ONLY';
export type ActivityStatus = 'SCHEDULED' | 'COMPLETED' | 'CANCELLED';
export type ParticipationStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELLED';
export type ParticipationOrigin = 'REQUEST' | 'INVITATION';

export const CATEGORY_LABELS: Record<ActivityCategory, string> = {
  SPORT_MOVEMENT: 'Sport et mouvement',
  CULTURE_ARTS: 'Culture et arts',
  CREATIVE_HOBBIES: 'Loisirs créatifs',
  GAMES_ENTERTAINMENT: 'Jeux et divertissement',
  FOOD_CONVIVIALITY: 'Repas et convivialité',
  OUTDOOR_NATURE: 'Plein air et nature',
  LEARNING_DIGITAL: 'Apprendre et numérique',
  WELLBEING_RELAXATION: 'Bien-être et détente',
  SOLIDARITY_VOLUNTEERING: 'Solidarité et bénévolat',
  OTHER: 'Autre',
};

export const TYPE_LABELS: Record<ActivityType, string> = {
  OUTING: 'Sortie',
  WORKSHOP: 'Atelier',
  GATHERING: 'Rencontre',
  TALK: 'Conférence',
  EVENT: 'Événement',
  ONLINE_MEETING: 'En ligne',
  OTHER: 'Autre',
};

/** Reponses de MS5. */
export interface ApiActivity {
  id: number;
  title: string;
  description: string | null;
  category: ActivityCategory;
  type: ActivityType;
  visibility: ActivityVisibility;
  location: string | null;
  city: string | null;
  startDateTime: string;
  endDateTime: string;
  maxCapacity: number;
  status: ActivityStatus;
  organizerId: string;
  organizerName: string;
  acceptedParticipationCount: number;
  pendingRequestCount: number;
  reviewCount: number;
  /** Version optimiste, a renvoyer telle quelle pour modifier (409 si quelqu'un a modifie entre-temps). */
  version?: number;
}

export interface ApiParticipation {
  id: number;
  activityId: number;
  activityTitle: string;
  activityStart: string;
  activityLocation: string | null;
  activityCity: string | null;
  organizerName: string;
  participantName: string;
  origin: ParticipationOrigin;
  status: ParticipationStatus;
  message: string | null;
}

export interface ApiReview {
  id: number;
  activityId: number;
  authorName: string;
  mine: boolean;
  rating: number;
  comment: string | null;
}

interface ApiContact {
  id: number;
  firstName: string;
  lastName: string;
  relationLabel: string | null;
  active: boolean;
}

/** Une activite telle que la page l'affiche. */
export interface HubActivity {
  id: number;
  title: string;
  description: string | null;
  label: string;
  when: string;
  day: number;
  month: string;
  place: string | null;
  organizerName: string;
  iOrganize: boolean;
  inviteOnly: boolean;
  cancelled: boolean;
  /** Places restantes (capacite moins les inscrits acceptes). */
  placesLeft: number;
  capacity: number;
  accepted: number;
  pendingRequests: number;
  /** Ma demande ou mon invitation pour cette activite, la plus recente. */
  mine: { id: number; status: ParticipationStatus; origin: ParticipationOrigin } | null;
  /** Note que j'ai donnee (activite passee), sinon null. */
  myRating: number | null;
  /** Mon avis complet, pour le modifier ou le retirer. */
  myReview: { id: number; rating: number; comment: string } | null;
  started: boolean;
  /** Reponse brute de MS5 (modification de la sortie). */
  raw: ApiActivity;
}

/** Ce que l'organisateur peut changer sur une sortie planifiee. */
export interface ActivityChanges {
  title: string;
  description: string;
  location: string;
  city: string;
  date: string;
  start: string;
  end: string;
  maxCapacity: number;
}

export interface HubInvitation {
  id: number;
  title: string;
  details: string;
  message: string | null;
}

export interface SocialHub {
  upcoming: HubActivity[];
  organized: HubActivity[];
  past: HubActivity[];
  invitations: HubInvitation[];
  contacts: { id: number; name: string }[];
}

export interface NewActivity {
  title: string;
  description: string;
  category: ActivityCategory;
  type: ActivityType;
  visibility: ActivityVisibility;
  location: string;
  city: string;
  date: string;
  start: string;
  end: string;
  maxCapacity: number;
}

/** Analyse de participation sociale de MS5 (fenetre 30 jours comparee aux 90 jours precedents). */
export interface ApiParticipationAnalysis {
  id: number;
  periodStart: string;
  periodEnd: string;
  windowDays: number;
  interactionCount: number;
  visitCount: number;
  activityCount: number;
  baselineAverage: number | null;
  variationPercent: number | null;
  trend: 'INCREASING' | 'DECREASING' | 'STABLE' | 'INSUFFICIENT_DATA';
  quality: 'COMPLETE' | 'PARTIAL' | 'INSUFFICIENT';
  computedAt: string;
  note: string | null;
}

export interface SocialAnalysis {
  title: string;
  text: string;
  tone: 'up' | 'down' | 'stable' | 'unknown';
  counts: { interactions: number; visits: number; activities: number };
  computedOn: string;
  partial: boolean;
}

/** Phrase lisible par une personne retraitee ; ce n'est pas un diagnostic (exportee pour les tests). */
export function toSocialAnalysis(a: ApiParticipationAnalysis): SocialAnalysis {
  const pct = a.variationPercent === null ? null : Math.round(Math.abs(a.variationPercent));
  const byTrend: Record<ApiParticipationAnalysis['trend'], Pick<SocialAnalysis, 'title' | 'text' | 'tone'>> = {
    INCREASING: { title: 'Plus d’échanges que d’habitude', text: `Vous avez eu environ ${pct} % de contacts en plus que les mois précédents.`, tone: 'up' },
    DECREASING: { title: 'Un peu moins d’échanges', text: `Environ ${pct} % de contacts en moins que les mois précédents. Pourquoi ne pas proposer une sortie ?`, tone: 'down' },
    STABLE: { title: 'Une vie sociale régulière', text: 'Vos échanges restent proches de vos habitudes.', tone: 'stable' },
    INSUFFICIENT_DATA: { title: 'Pas encore assez d’historique', text: 'Il faut quelques semaines d’échanges enregistrés pour comparer.', tone: 'unknown' },
  };
  return {
    ...byTrend[a.trend],
    counts: { interactions: a.interactionCount, visits: a.visitCount, activities: a.activityCount },
    computedOn: new Date(a.computedAt).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long' }),
    partial: a.quality === 'PARTIAL',
  };
}

@Injectable({ providedIn: 'root' })
export class SocialActivitiesDataService {
  private readonly http = inject(HttpClient);
  private readonly api = `${inject(APP_CONFIG).apiBaseUrl}/api`;

  /** withContacts : le carnet de « Mes proches » (reserve aux retraites) pour inviter un proche. */
  load(myUserId: string, withContacts: boolean): Observable<SocialHub> {
    return forkJoin({
      upcoming: this.http.get<ApiActivity[]>(`${this.api}/activities/upcoming`),
      past: this.http.get<ApiActivity[]>(`${this.api}/activities/past`),
      organized: this.http.get<ApiActivity[]>(`${this.api}/activities/mine`),
      participations: this.http.get<ApiParticipation[]>(`${this.api}/participations/mine`),
      reviews: this.http.get<ApiReview[]>(`${this.api}/reviews/mine`).pipe(catchError(() => of([] as ApiReview[]))),
      contacts: withContacts
        ? this.http.get<ApiContact[]>(`${this.api}/contacts`).pipe(catchError(() => of([] as ApiContact[])))
        : of([] as ApiContact[]),
    }).pipe(map((d) => toSocialHub(d, myUserId, new Date())));
  }

  /** Derniere analyse ; si aucune n'existe encore (404), elle est calculee. null si le service refuse ou ne repond pas. */
  analysis(): Observable<SocialAnalysis | null> {
    const recompute = this.http.post<ApiParticipationAnalysis>(`${this.api}/participation-analyses/me/recompute`, {});
    return this.http.get<ApiParticipationAnalysis>(`${this.api}/participation-analyses/me`).pipe(
      catchError((e: HttpErrorResponse) => (e.status === 404 ? recompute : throwError(() => e))),
      map(toSocialAnalysis),
      catchError(() => of(null)),
    );
  }

  recomputeAnalysis(): Observable<SocialAnalysis> {
    return this.http
      .post<ApiParticipationAnalysis>(`${this.api}/participation-analyses/me/recompute`, {})
      .pipe(map(toSocialAnalysis));
  }

  participants(activityId: number): Observable<ApiParticipation[]> {
    return this.http.get<ApiParticipation[]>(`${this.api}/activities/${activityId}/participations`);
  }

  create(a: NewActivity): Observable<unknown> {
    return this.http.post(`${this.api}/activities`, {
      title: a.title,
      description: a.description || null,
      category: a.category,
      type: a.type,
      visibility: a.visibility,
      location: a.location || null,
      city: a.city || null,
      startDateTime: `${a.date}T${a.start}:00`,
      endDateTime: `${a.date}T${a.end}:00`,
      maxCapacity: a.maxCapacity,
    });
  }

  cancelActivity(id: number): Observable<unknown> {
    return this.http.patch(`${this.api}/activities/${id}/cancel`, null);
  }

  join(activityId: number): Observable<unknown> {
    return this.http.post(`${this.api}/activities/${activityId}/participations`, {});
  }

  /** Retraite : un proche de son carnet (contactId). Aidant : la personne retraitee qu'il accompagne (inviteeUserId). */
  invite(activityId: number, target: { contactId: number } | { inviteeUserId: string }): Observable<unknown> {
    return this.http.post(`${this.api}/activities/${activityId}/invitations`, target);
  }

  answer(participationId: number, accept: boolean): Observable<unknown> {
    return this.http.patch(`${this.api}/participations/${participationId}/${accept ? 'accept' : 'reject'}`, null);
  }

  cancelParticipation(participationId: number): Observable<unknown> {
    return this.http.patch(`${this.api}/participations/${participationId}/cancel`, null);
  }

  update(a: ApiActivity, c: ActivityChanges): Observable<unknown> {
    return this.http.put(`${this.api}/activities/${a.id}`, {
      title: c.title,
      description: c.description || null,
      category: a.category,
      type: a.type,
      location: c.location || null,
      city: c.city || null,
      startDateTime: `${c.date}T${c.start}:00`,
      endDateTime: `${c.date}T${c.end}:00`,
      maxCapacity: c.maxCapacity,
      version: a.version,
    });
  }

  updateReview(id: number, rating: number, comment: string): Observable<unknown> {
    return this.http.put(`${this.api}/reviews/${id}`, { rating, comment: comment || null });
  }

  deleteReview(id: number): Observable<unknown> {
    return this.http.delete(`${this.api}/reviews/${id}`);
  }

  review(activityId: number, rating: number, comment: string): Observable<unknown> {
    return this.http.post(`${this.api}/activities/${activityId}/reviews`, { rating, comment: comment || null });
  }
}

const RANK: Record<ParticipationStatus, number> = { ACCEPTED: 3, PENDING: 2, REJECTED: 1, CANCELLED: 0 };

export function toSocialHub(
  d: {
    upcoming: ApiActivity[];
    past: ApiActivity[];
    organized: ApiActivity[];
    participations: ApiParticipation[];
    reviews: ApiReview[];
    contacts: ApiContact[];
  },
  myUserId: string,
  now: Date,
): SocialHub {
  // Plusieurs lignes possibles pour une activite (demande annulee puis refaite) : on garde la plus utile.
  const mine = new Map<number, ApiParticipation>();
  for (const p of d.participations) {
    const current = mine.get(p.activityId);
    if (!current || RANK[p.status] > RANK[current.status]) mine.set(p.activityId, p);
  }
  const myReviews = new Map(d.reviews.filter((r) => r.mine).map((r) => [r.activityId, r]));
  const view = (a: ApiActivity) => toHubActivity(a, myUserId, mine.get(a.id) ?? null, myReviews.get(a.id) ?? null, now);

  return {
    upcoming: d.upcoming.map(view),
    organized: [...d.organized]
      .filter((a) => new Date(a.endDateTime) > now && a.status !== 'CANCELLED')
      .sort((a, b) => a.startDateTime.localeCompare(b.startDateTime))
      .map(view),
    // Passees : celles du catalogue ou j'etais inscrit(e), ou que j'ai organisees.
    past: d.past
      .filter((a) => a.organizerId === myUserId || mine.get(a.id)?.status === 'ACCEPTED')
      .map(view),
    invitations: d.participations
      .filter((p) => p.origin === 'INVITATION' && p.status === 'PENDING' && new Date(p.activityStart) > now)
      .map((p) => ({
        id: p.id,
        title: p.activityTitle,
        details: [capitalize(dayTime(new Date(p.activityStart))), place(p.activityLocation, p.activityCity), `invitation ${deName(p.organizerName)}`]
          .filter(Boolean)
          .join(', '),
        message: p.message,
      })),
    contacts: d.contacts
      .filter((c) => c.active)
      .map((c) => ({ id: c.id, name: `${c.firstName} ${c.lastName}${c.relationLabel ? ` (${c.relationLabel})` : ''}` })),
  };
}

function toHubActivity(a: ApiActivity, me: string, p: ApiParticipation | null, review: ApiReview | null, now: Date): HubActivity {
  const rating = review?.rating ?? null;
  const start = new Date(a.startDateTime);
  const end = new Date(a.endDateTime);
  return {
    id: a.id,
    title: a.title,
    description: a.description,
    label: `${TYPE_LABELS[a.type]} · ${CATEGORY_LABELS[a.category]}`,
    when: `${capitalize(start.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }))}, ${hour(start)} – ${hour(end)}`,
    day: start.getDate(),
    month: start.toLocaleDateString('fr-FR', { month: 'short' }).replace('.', ''),
    place: place(a.location, a.city),
    organizerName: a.organizerName,
    iOrganize: a.organizerId === me,
    inviteOnly: a.visibility === 'INVITATION_ONLY',
    cancelled: a.status === 'CANCELLED',
    placesLeft: Math.max(0, a.maxCapacity - a.acceptedParticipationCount),
    capacity: a.maxCapacity,
    accepted: a.acceptedParticipationCount,
    pendingRequests: a.pendingRequestCount,
    mine: p && { id: p.id, status: p.status, origin: p.origin },
    myRating: rating,
    myReview: review ? { id: review.id, rating: review.rating, comment: review.comment ?? '' } : null,
    started: start <= now,
    raw: a,
  };
}

function place(location: string | null, city: string | null): string | null {
  return [location, city].filter(Boolean).join(', ') || null;
}

function hour(d: Date): string {
  return d.getMinutes() ? `${d.getHours()} h ${String(d.getMinutes()).padStart(2, '0')}` : `${d.getHours()} h`;
}

function dayTime(d: Date): string {
  return `${d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' })} à ${hour(d)}`;
}

function capitalize(s: string): string {
  return s.charAt(0).toUpperCase() + s.slice(1);
}
