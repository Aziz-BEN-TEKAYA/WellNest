import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../config/app-config';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let auth: { token: ReturnType<typeof vi.fn>; isLoggedIn: () => boolean; readOnly: () => boolean; login: ReturnType<typeof vi.fn> };

  function setup(loggedIn: boolean, token: string | null, readOnly = false): void {
    auth = { token: vi.fn().mockResolvedValue(token), isLoggedIn: () => loggedIn, readOnly: () => readOnly, login: vi.fn().mockResolvedValue(undefined) };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  }

  afterEach(() => backend.verify());

  it('ajoute le jeton aux appels de notre API', async () => {
    setup(true, 'abc');
    http.get('/api/health/profiles/user/u1/allergies').subscribe();
    await Promise.resolve();
    const req = backend.expectOne('/api/health/profiles/user/u1/allergies');
    expect(req.request.headers.get('Authorization')).toBe('Bearer abc');
    req.flush({});
  });

  it("lecture seule (admin qui consulte un senior) : les lectures passent, aucune modification n'est envoyee", async () => {
    setup(true, 'abc', true);
    let error: { status?: number; error?: { message?: string } } | undefined;
    http.post('/api/nutrition/meals', {}).subscribe({ error: (e) => (error = e) });
    http.delete('/api/health/appointments/3').subscribe({ error: () => undefined });
    backend.expectNone('/api/nutrition/meals');
    backend.expectNone('/api/health/appointments/3');
    expect(error?.status).toBe(403);
    expect(error?.error?.message).toContain('Lecture seule');
    http.get('/api/nutrition/meals').subscribe();
    await Promise.resolve();
    backend.expectOne('/api/nutrition/meals').flush([]);
  });

  it('n ajoute jamais le jeton vers un autre site', () => {
    setup(true, 'abc');
    http.get('https://exemple.org/data').subscribe();
    const req = backend.expectOne('https://exemple.org/data');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('renvoie vers la connexion quand la session a expire (401)', async () => {
    setup(true, 'expire');
    http.get('/api/nutrition/meals').subscribe({ error: () => undefined });
    await Promise.resolve();
    backend.expectOne('/api/nutrition/meals').flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(auth.login).toHaveBeenCalled();
  });

  it('laisse un 403 a la page, sans reconnexion', async () => {
    setup(true, 'abc');
    let status = 0;
    http.get('/api/health/profiles/2').subscribe({ error: (e) => (status = e.status) });
    await Promise.resolve();
    backend.expectOne('/api/health/profiles/2').flush(null, { status: 403, statusText: 'Forbidden' });
    expect(status).toBe(403);
    expect(auth.login).not.toHaveBeenCalled();
  });

  it('en mode demonstration, un 401 ne declenche pas de connexion', async () => {
    setup(false, null);
    http.get('/api/nutrition/meals').subscribe({ error: () => undefined });
    await Promise.resolve();
    const req = backend.expectOne('/api/nutrition/meals');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(auth.login).not.toHaveBeenCalled();
  });
});
