import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, of } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';

/** Reponse de l'assistant (MS7) : POST /api/v1/ai/users/{id}/assistant. */
export interface AssistantReply {
  kind: 'ANSWER' | 'EMERGENCY' | 'MEDICAL' | 'NOT_UNDERSTOOD';
  text: string;
  intent: string | null;
  confidence: number | null;
  details: string[];
  links: { label: string; path: string }[];
  suggestions: string[];
}

/** Questions proposees si MS7 ne repond pas. */
export const FALLBACK_QUESTIONS = [
  "Comment s'est passée ma semaine ?",
  "Quelle activité puis-je faire aujourd'hui ?",
  'Quelles sorties sont prévues ?',
  'Quand est mon prochain rendez-vous ?',
];

/** Reponse affichee quand MS7 est injoignable : l'urgence reste toujours accessible. */
export const OFFLINE_REPLY: AssistantReply = {
  kind: 'ANSWER',
  text: "Je ne suis pas disponible pour le moment. En cas d'urgence, appelez le 190 (SAMU).",
  intent: null,
  confidence: null,
  details: [],
  links: [],
  suggestions: [],
};

@Injectable({ providedIn: 'root' })
export class AssistantDataService {
  private readonly http = inject(HttpClient);
  private readonly user = inject(CurrentUserService);
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/v1/ai`;

  ask(message: string): Observable<AssistantReply> {
    const url = `${this.baseUrl}/users/${encodeURIComponent(this.user.userId())}/assistant`;
    return this.http.post<AssistantReply>(url, { message }).pipe(catchError(() => of(OFFLINE_REPLY)));
  }

  questions(): Observable<string[]> {
    return this.http
      .get<string[]>(`${this.baseUrl}/assistant/questions`)
      .pipe(catchError(() => of(FALLBACK_QUESTIONS)));
  }
}
