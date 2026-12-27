import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { APP_CONFIG } from '../config/app-config';
import { AuthService } from './auth.service';

/**
 * Ajoute "Authorization: Bearer <token>" aux appels vers NOTRE API (/api/... ou apiBaseUrl),
 * jamais vers un autre site. Rien n'est ajoute en mode demonstration.
 * Les fonctionnalites n'ont rien a faire : HttpClient suffit.
 *
 * Si l'API repond 401 alors que l'utilisateur est connecte (session Keycloak expiree ou revoquee),
 * il est renvoye vers la page de connexion. Un 403 (donnees d'un autre senior, role insuffisant)
 * est laisse a la page, qui affiche son message d'erreur.
 * En lecture seule (administrateur qui consulte un senior), les POST/PUT/PATCH/DELETE sont refuses ici.
 */
export const READ_ONLY_MESSAGE = "Lecture seule : l'administrateur consulte les données de la personne retraitée sans pouvoir les modifier.";

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const apiBaseUrl = inject(APP_CONFIG).apiBaseUrl;
  const isOurApi = request.url.startsWith('/api/') || (apiBaseUrl !== '' && request.url.startsWith(apiBaseUrl));
  if (!isOurApi) {
    return next(request);
  }
  // Administrateur qui consulte un senior : lecture seule, aucune modification n'est envoyee.
  if (auth.readOnly() && request.method !== 'GET') {
    return throwError(() => new HttpErrorResponse({
      url: request.url,
      status: 403,
      statusText: 'Lecture seule',
      error: { message: READ_ONLY_MESSAGE },
    }));
  }
  return from(auth.token()).pipe(
    switchMap((token) => next(token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request)),
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && auth.isLoggedIn()) {
        void auth.login();
      }
      return throwError(() => error);
    }),
  );
};
