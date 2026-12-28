import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { ActivityGoal } from '../data-access/activity.models';
import { GoalsAndLimits } from './goals-and-limits';

describe('Mes objectifs et mes consignes', () => {
  const base = `${DEFAULT_APP_CONFIG.apiBaseUrl}/api/v1/activity`;
  const steps: ActivityGoal = { id: 4, userId: 'fatima', goalType: 'DAILY_STEPS', targetValue: 4000, startDate: '2026-12-01', endDate: null, active: true };

  function setup(goals: ActivityGoal[]) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: CurrentUserService, useValue: { userId: () => 'fatima', viewsFollowedSenior: () => false } },
      ],
    });
    const fixture = TestBed.createComponent(GoalsAndLimits);
    fixture.componentRef.setInput('goals', goals);
    fixture.componentRef.setInput('restrictions', []);
    fixture.detectChanges();
    return { fixture, http: TestBed.inject(HttpTestingController), el: fixture.nativeElement as HTMLElement };
  }

  const click = (el: HTMLElement, text: string) =>
    ([...el.querySelectorAll('button')].find((b) => b.textContent?.replace(/\s+/g, ' ').trim() === text) as HTMLButtonElement).click();

  it('affiche les objectifs et modifie celui qui existe', () => {
    const { fixture, http, el } = setup([steps]);
    expect(el.textContent?.replace(/\s+/g, ' ')).toContain('4 000 pas');
    click(el, 'Changer');
    fixture.detectChanges();
    click(el, '5 000 pas');
    const req = http.expectOne(`${base}/goals/4`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toMatchObject({ userId: 'fatima', goalType: 'DAILY_STEPS', targetValue: 5000, startDate: '2026-12-01', active: true });
    req.flush({});
    http.verify();
  });

  it('cree un objectif absent', () => {
    const { fixture, http, el } = setup([]);
    const buttons = [...el.querySelectorAll('button')].filter((b) => b.textContent?.includes('Fixer un objectif'));
    expect(buttons.length).toBe(3);
    buttons[2].click();
    fixture.detectChanges();
    click(el, '3 fois');
    const req = http.expectOne(`${base}/goals`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toMatchObject({ goalType: 'SESSIONS_PER_WEEK', targetValue: 3 });
    req.flush({});
    http.verify();
  });
});
