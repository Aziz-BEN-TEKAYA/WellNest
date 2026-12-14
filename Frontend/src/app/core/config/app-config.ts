import { InjectionToken } from '@angular/core';

/**
 * Configuration globale de l'application.
 *
 * - apiBaseUrl : prefixe des appels HTTP. Vide en developpement : le proxy d'Angular
 *   (proxy.conf.json) envoie chaque /api/... a l'API Gateway (http://localhost:8888).
 * - keycloak : connexion des utilisateurs (realm "wellnest", client public "wellnest-frontend", PKCE).
 *   enabled=false : pas de connexion, l'utilisateur de demonstration est utilise.
 * - demoUser : utilisateur utilise quand Keycloak est desactive ou injoignable.
 *   Son id est le "sub" du senior de test du realm : les donnees se recoupent avec ou sans Keycloak.
 */
export interface AppConfig {
  apiBaseUrl: string;
  keycloak: { enabled: boolean; url: string; realm: string; clientId: string };
  demoUser: { id: string; firstName: string };
}

export const APP_CONFIG = new InjectionToken<AppConfig>('APP_CONFIG');

export const DEFAULT_APP_CONFIG: AppConfig = {
  apiBaseUrl: '',
  keycloak: {
    enabled: true,
    url: 'http://localhost:8180',
    realm: 'wellnest',
    clientId: 'wellnest-frontend',
  },
  demoUser: { id: '6f1c2a3e-0001-4a1b-9c1d-000000000001', firstName: 'Fatima' },
};
