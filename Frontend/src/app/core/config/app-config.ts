import { InjectionToken } from '@angular/core';

/**
 * Configuration globale de l'application.
 *
 * - apiBaseUrl : prefixe des appels HTTP. Vide en developpement : le proxy d'Angular
 *   (proxy.conf.json) redirige chaque /api/... vers le bon microservice.
 *   Quand l'API Gateway existera : 'http://localhost:8080'.
 * - demoUser : utilisateur de demonstration, en attendant Keycloak.
 */
export interface AppConfig {
  apiBaseUrl: string;
  demoUser: { id: string; firstName: string };
}

export const APP_CONFIG = new InjectionToken<AppConfig>('APP_CONFIG');

export const DEFAULT_APP_CONFIG: AppConfig = {
  apiBaseUrl: '',
  demoUser: { id: '1', firstName: 'Fatma' },
};
