import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { EmergencyPass, EmergencyPassInput, EmergencyPassPublic } from './emergency-pass.model';

/** Passeport d'urgence (MS3 Health Profile, /api/health). */
@Injectable({ providedIn: 'root' })
export class EmergencyPassService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/health`;

  getByProfile(profileId: number): Observable<EmergencyPass> {
    return this.http.get<EmergencyPass>(`${this.baseUrl}/profiles/${profileId}/emergency-pass`);
  }

  upsertByProfile(profileId: number, payload: EmergencyPassInput): Observable<EmergencyPass> {
    return this.http.put<EmergencyPass>(`${this.baseUrl}/profiles/${profileId}/emergency-pass`, payload);
  }

  rotateToken(profileId: number): Observable<EmergencyPass> {
    return this.http.post<EmergencyPass>(`${this.baseUrl}/profiles/${profileId}/emergency-pass/rotate-token`, {});
  }

  /** Lien du QR code : appele sans connexion. */
  getPublicByToken(token: string): Observable<EmergencyPassPublic> {
    return this.http.get<EmergencyPassPublic>(`${this.baseUrl}/emergency-pass/${token}`);
  }
}
