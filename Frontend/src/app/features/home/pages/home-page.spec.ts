import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { HomePage } from './home-page';

describe('HomePage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<HomePage>;
  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? '';
  const answer = (path: string, body: object) =>
    http.expectOne((r) => r.url === path).flush(body);
  const fail = (path: string) =>
    http.expectOne((r) => r.url === path).flush(null, { status: 503, statusText: 'Service Unavailable' });

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HomePage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: CurrentUserService, useValue: { userId: () => 'u1', firstName: () => 'Fatima', viewsFollowedSenior: () => false } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('affiche le resume de l AI Engine et les vraies donnees de chaque microservice', () => {
    answer('/api/v1/ai/users/u1/daily-report', { summary: 'Belle semaine de marche.' });
    answer('/api/v1/activity/daily', [{ steps: 3000 }]);
    answer('/api/v1/activity/goals', [{ goalType: 'DAILY_STEPS', targetValue: 4000 }]);
    answer('/api/v1/activity/sessions', [{ durationMinutes: 30 }, { durationMinutes: 15 }]);
    answer('/api/nutrition/water', [{ quantiteEau: 250 }, { quantiteEau: 250 }]);
    answer('/api/nutrition/meals', [{ caloriesTotales: 365 }]);
    answer('/api/nutrition/goals', [{ objectifCalories: 1800, objectifEau: 1500, statut: 'ACTIF' }]);
    answer('/api/v1/sleep-wellness/sleep-records', { content: [{ sleepDate: '2026-12-01', durationMinutes: 430, sleepQuality: 4 }] });
    answer('/api/v1/store/orders', [{ id: 7, orderDate: '2026-12-20T10:00:00', status: 'PAID' }]);
    fixture.detectChanges();

    expect(text()).toContain('Belle semaine de marche.');
    expect(text()).toContain('Objectif : 4');
    expect(text()).toContain('45 min');
    expect(text()).toContain('2 verres');
    expect(text()).toContain('Objectif : 6 verres');
    expect(text()).toContain('365 kcal');
    expect(text()).toContain('7 h 10');
    expect(text()).toContain('Payée');
    expect(text()).not.toContain('Données simulées');
  });

  it('un microservice arrete n empeche pas l accueil de s afficher', () => {
    http.expectOne((r) => r.url === '/api/v1/ai/users/u1/daily-report').flush(null, { status: 404, statusText: 'Not Found' });
    answer('/api/v1/activity/daily', []);
    answer('/api/v1/activity/goals', []);
    answer('/api/v1/activity/sessions', []);
    fail('/api/nutrition/water');
    fail('/api/nutrition/meals');
    fail('/api/nutrition/goals');
    fail('/api/v1/sleep-wellness/sleep-records');
    answer('/api/v1/store/orders', []);
    fixture.detectChanges();

    expect(text()).toContain('Votre résumé apparaîtra ici');
    expect(text()).toContain('Pas encore notés aujourd’hui');
    expect(text()).toContain('Aucune activité aujourd’hui');
    expect(text()).toContain('Indisponible pour le moment');
    expect(text()).toContain('Aucune commande');
  });

  it('envoie l identifiant de l utilisateur au service Sommeil dans l en-tete X-User-Id', () => {
    const sleep = http.expectOne((r) => r.url === '/api/v1/sleep-wellness/sleep-records');
    expect(sleep.request.headers.get('X-User-Id')).toBe('u1');
    sleep.flush({ content: [] });
    http.match(() => true).forEach((r) => r.flush([]));
  });
});
