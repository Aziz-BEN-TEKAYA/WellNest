import { Inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { APP_CONFIG, AppConfig } from '../../../core/config/app-config';
import { EmergencyPass } from './emergency-pass.model';

@Injectable({ providedIn: 'root' })
export class EmergencyPassService {
  private readonly baseUrl: string;

  constructor(
    private readonly http: HttpClient,
    @Inject(APP_CONFIG) config: AppConfig
  ) {
    this.baseUrl = `${config.apiBaseUrl}/api/health`;
  }

  getByProfile(profileId: number): Observable<EmergencyPass> {
    return this.http.get<EmergencyPass>(`${this.baseUrl}/profiles/${profileId}/emergency-pass`);
  }

  upsertByProfile(profileId: number, payload: EmergencyPass): Observable<EmergencyPass> {
    return this.http.put<EmergencyPass>(`${this.baseUrl}/profiles/${profileId}/emergency-pass`, payload);
  }

  rotateToken(profileId: number): Observable<EmergencyPass> {
    return this.http.post<EmergencyPass>(
      `${this.baseUrl}/profiles/${profileId}/emergency-pass/rotate-token`,
      {}
    );
  }

  getPublicByToken(token: string): Observable<EmergencyPass> {
    return this.http.get<EmergencyPass>(`${this.baseUrl}/emergency-pass/${token}`);
  }
}
