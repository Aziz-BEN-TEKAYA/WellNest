import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { SpeechService } from '../../../core/services/speech.service';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { DailyReport } from '../data-access/daily-report.data';
import { DailyReportPage } from './daily-report-page';

const URL = '/api/v1/ai/users/u1/daily-report';
const REPORT: DailyReport = {
  userId: 'u1',
  date: '2026-12-15',
  summary: 'Un point mérite un peu d\'attention cette semaine.',
  goingWell: [],
  toWatch: ['Vous avez un peu moins marché cette semaine.'],
  ideas: ['Une petite sortie.'],
  limitsNote: "Ce n'est pas un avis médical.",
  generatedBy: 'RULES',
  simulated: false,
};

describe('DailyReportPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<DailyReportPage>;
  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? '';

  const speech = { supported: true, speaking: signal(false), speak: vi.fn(), stop: vi.fn() };
  const button = (label: string) =>
    [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((b) => b.textContent?.includes(label));

  beforeEach(() => {
    speech.speak.mockClear();
    speech.stop.mockClear();
    TestBed.configureTestingModule({
      imports: [DailyReportPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: CurrentUserService, useValue: { userId: () => 'u1', firstName: () => 'Fatima' } },
        { provide: SpeechService, useValue: speech },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DailyReportPage);
  });

  it('affiche le rapport, sans section vide ni etiquette de simulation', async () => {
    http.expectOne(URL).flush(REPORT);
    await fixture.whenStable();
    expect(text()).toContain('Vous avez un peu moins marché cette semaine.');
    expect(text()).not.toContain('Ce qui va bien');
    expect(text()).not.toContain('Données simulées');
  });

  it('signale des donnees simulees', async () => {
    http.expectOne(URL).flush({ ...REPORT, simulated: true });
    await fixture.whenStable();
    expect(text()).toContain('Données simulées');
  });

  it('404 : pas encore de rapport, ce n\'est pas une erreur', async () => {
    http.expectOne(URL).flush({ detail: 'Aucun rapport' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
    expect(text()).toContain("Pas encore de rapport aujourd'hui");
  });

  it('service arrete : message et bouton Reessayer qui relance l\'appel', async () => {
    http.expectOne(URL).flush(null, { status: 503, statusText: 'Service Unavailable' });
    await fixture.whenStable();
    expect(text()).toContain("n'a pas pu être chargé");
    (fixture.nativeElement as HTMLElement).querySelector('button')?.click();
    http.expectOne(URL).flush(REPORT);
    await fixture.whenStable();
    expect(text()).toContain(REPORT.summary);
  });

  it('Ecouter lit tout le rapport a voix haute (FT3)', async () => {
    http.expectOne(URL).flush(REPORT);
    await fixture.whenStable();
    button('Écouter mon rapport')?.click();
    const lu = speech.speak.mock.calls[0][0] as string;
    expect(lu).toContain(REPORT.summary);
    expect(lu).toContain('À surveiller doucement.');
    expect(lu).toContain('Une petite sortie.');
    expect(lu).toContain(REPORT.limitsNote);
  });

  it('Imprimer ouvre l impression du navigateur', async () => {
    const print = vi.spyOn(window, 'print').mockImplementation(() => undefined);
    http.expectOne(URL).flush(REPORT);
    await fixture.whenStable();
    button('Imprimer')?.click();
    expect(print).toHaveBeenCalled();
    expect(speech.stop).toHaveBeenCalled();
    print.mockRestore();
  });
});
