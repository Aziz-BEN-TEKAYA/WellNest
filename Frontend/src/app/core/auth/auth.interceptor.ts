import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { APP_CONFIG } from '../config/app-config';
import { AuthService } from './auth.service';

/**
 * Ajoute "Authorization: Bearer <token>" aux appels vers NOTRE API (/api/... ou apiBaseUrl),
 * jamais vers un autre site. Rien n'est ajoute en mode demonstration.
 * Les fonctionnalites n'ont rien a faire : HttpClient suffit.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const apiBaseUrl = inject(APP_CONFIG).apiBaseUrl;
  const isOurApi = request.url.startsWith('/api/') || (apiBaseUrl !== '' && request.url.startsWith(apiBaseUrl));
  if (!isOurApi) {
    return next(request);
  }
  return from(auth.token()).pipe(
    switchMap((token) => next(token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request)),
  );
};
