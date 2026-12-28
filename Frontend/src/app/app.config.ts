import { ApplicationConfig, LOCALE_ID, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding, withInMemoryScrolling, withNavigationErrorHandler } from '@angular/router';
import { routes } from './app.routes';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from './core/config/app-config';
import { AuthService } from './core/auth/auth.service';
import { authInterceptor } from './core/auth/auth.interceptor';
import { reloadOnStaleBuild } from './core/routing/stale-build';

registerLocaleData(localeFr);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // Onglet ouvert avant une reconstruction du front : la page est rechargee (core/routing/stale-build.ts)
    provideRouter(routes, withComponentInputBinding(), withInMemoryScrolling({ scrollPositionRestoration: 'top' }),
      withNavigationErrorHandler((event) => reloadOnStaleBuild(event))),
    // Le token Keycloak est ajoute automatiquement aux appels /api/... (core/auth/auth.interceptor.ts)
    provideHttpClient(withFetch(), withInterceptors([authInterceptor])),
    { provide: LOCALE_ID, useValue: 'fr-FR' },
    { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
    // Connexion Keycloak AVANT le premier affichage (redirection vers la page de connexion WellNest)
    provideAppInitializer(() => inject(AuthService).init()),
  ],
};
