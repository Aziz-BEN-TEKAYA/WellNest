import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { AssistantReply } from '../data-access/assistant.data';
import { AssistantPanel } from './assistant-panel';

const ASK_URL = '/api/v1/ai/users/u1/assistant';

describe('AssistantPanel', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<AssistantPanel>;
  const el = () => fixture.nativeElement as HTMLElement;
  const reply = (over: Partial<AssistantReply>): AssistantReply => ({
    kind: 'ANSWER', text: '', intent: null, confidence: null, details: [], links: [], suggestions: [], ...over,
  });

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AssistantPanel],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: CurrentUserService, useValue: { userId: () => 'u1', firstName: () => 'Fatima' } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AssistantPanel);
    fixture.detectChanges();
  });

  function openPanel(questions: string[] = ['Quelles sorties sont prévues ?']): void {
    el().querySelector<HTMLButtonElement>('.launcher')!.click();
    fixture.detectChanges();
    http.expectOne('/api/v1/ai/assistant/questions').flush(questions);
    fixture.detectChanges();
  }

  it('pose une question toute prete et affiche la reponse avec ses liens', () => {
    openPanel();
    el().querySelector<HTMLButtonElement>('.chip')!.click();
    const req = http.expectOne(ASK_URL);
    expect(req.request.body).toEqual({ message: 'Quelles sorties sont prévues ?' });
    req.flush(reply({
      text: 'Voici les prochaines sorties.', details: ['Club de lecture, jeudi 7 janvier à 16 h'],
      links: [{ label: 'Sorties et activités', path: '/sorties' }], suggestions: ['Comment contacter un proche ?'],
    }));
    fixture.detectChanges();
    expect(el().querySelector('.me')?.textContent).toContain('Quelles sorties');
    expect(el().querySelector('.bot li')?.textContent).toContain('Club de lecture');
    expect(el().querySelector('a[href="/sorties"]')?.textContent).toContain('Sorties et activités');
    expect(el().querySelector('.chip')?.textContent).toContain('contacter un proche');
  });

  it('urgence : bouton pour appeler le 190', async () => {
    openPanel();
    await fixture.whenStable();
    const input = el().querySelector<HTMLInputElement>('input')!;
    input.value = 'Je suis tombée';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();
    el().querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne(ASK_URL).flush(reply({ kind: 'EMERGENCY', text: 'Appelez tout de suite le 190 (SAMU).' }));
    fixture.detectChanges();
    expect(el().querySelector('.urgent')).not.toBeNull();
    expect(el().querySelector('a[href="tel:190"]')?.textContent).toContain('Appeler le 190');
  });

  it('MS7 injoignable : message de repli qui rappelle le 190', () => {
    openPanel();
    el().querySelector<HTMLButtonElement>('.chip')!.click();
    http.expectOne(ASK_URL).flush(null, { status: 503, statusText: 'Indisponible' });
    fixture.detectChanges();
    expect(el().querySelector('.bot')?.textContent).toContain('190');
  });
});
