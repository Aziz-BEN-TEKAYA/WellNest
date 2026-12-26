import { TestBed } from '@angular/core/testing';
import { firstValueFrom, of, throwError } from 'rxjs';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { toIsoDate, addDays } from '../../../shared/utils/dates';
import { ActivityApiService } from './activity-api.service';
import { ActivityDashboardFacade } from './activity-dashboard.facade';
import { ActivityType, DailySummary } from './activity.models';

const TODAY = new Date(2026, 10, 25); // 25 novembre 2026

function summary(daysAgo: number, steps: number): DailySummary {
  return {
    id: daysAgo + 1,
    userId: '1',
    date: toIsoDate(addDays(TODAY, -daysAgo)),
    steps,
    distanceMeters: 2100,
    activeMinutes: 42,
    sedentaryMinutes: 320,
    source: 'MANUAL',
  };
}

function type(id: number, name: string, categoryId: number, intensity: ActivityType['intensity']): ActivityType {
  return { id, name, intensity, metValue: 3, suitableForSeniors: true, description: null, categoryId, categoryName: `Cat ${categoryId}` };
}

describe('ActivityDashboardFacade', () => {
  let api: Record<string, ReturnType<typeof vi.fn>>;

  beforeEach(() => {
    api = {
      dailySummaries: vi.fn(() => of([summary(0, 3240), summary(1, 5100), summary(3, 6120)])),
      activeGoals: vi.fn(() => of([{ id: 1, userId: '1', goalType: 'DAILY_STEPS', targetValue: 4000, startDate: '2026-11-01', endDate: null, active: true }])),
      alerts: vi.fn(() => of([{ id: 1, userId: '1', detectedOn: '2026-11-25', alertType: 'STEP_DROP', baselineValue: 4600, observedValue: 3900, deviationPercent: -15.2, status: 'NEW' }])),
      suitableActivityTypes: vi.fn(() => of([type(1, 'Aquagym', 5, 'MODERATE'), type(2, 'Marche lente', 1, 'LOW'), type(3, 'Course', 1, 'HIGH'), type(4, 'Tai-chi', 2, 'LOW')])),
      restrictions: vi.fn(() => of([{ id: 1, userId: '1', maxIntensity: 'LOW', origin: 'PROFESSIONAL', notes: "pas d'effort intense", excludedCategories: [{ id: 5, name: 'Aquatique' }] }])),
      sessions: vi.fn(() => of([])),
      healthHistory: vi.fn(() => of([])),
    };
    TestBed.configureTestingModule({
      providers: [
        { provide: ActivityApiService, useValue: api },
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
      ],
    });
  });

  it('calcule les chiffres du jour et le meilleur jour', async () => {
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.today?.steps).toBe(3240);
    expect(d.today?.distanceKm).toBe(2.1);
    expect(d.stepGoal).toBe(4000);
    expect(Math.round(d.todayPercent ?? 0)).toBe(81);
    expect(d.bestDay?.steps).toBe(6120);
  });

  it('construit 7 barres, la derniere etant aujourd hui, avec 0 les jours sans donnees', async () => {
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.week).toHaveLength(7);
    expect(d.week[6]).toMatchObject({ label: "Aujourd'hui", value: 3240 });
    expect(d.week[5].value).toBe(5100);
    expect(d.week[4].value).toBe(0);
  });

  it('respecte les consignes : categorie exclue et intensite maximale', async () => {
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.ideas.map((i) => i.name)).toEqual(['Marche lente', 'Tai-chi']);
    expect(d.ideasSubtitle).toContain("pas d'effort intense");
  });

  it('tient compte des antecedents du dossier sante pour l effort et les conseils', async () => {
    api['restrictions'] = vi.fn(() => of([]));
    api['healthHistory'] = vi.fn(() => of(['Arthrose du genou', 'Diabète type 2']));
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.ideas.map((i) => i.name)).toEqual(['Marche lente', 'Tai-chi', 'Aquagym']);
    expect(d.ideasSubtitle).toBe('Choisies selon vos antécédents.');
    expect(d.healthAdvice.map((a) => a.condition)).toEqual(['Arthrose', 'Diabète']);
  });

  it('ignore un dossier sante indisponible', async () => {
    api['healthHistory'] = vi.fn(() => throwError(() => new Error('503')));
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.failedParts).toEqual([]);
    expect(d.healthAdvice).toEqual([]);
  });

  it('traduit une alerte de baisse de pas en message bienveillant', async () => {
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.alert?.title).toBe("Un peu moins d'activité cette semaine");
    // Format francais : espace fine insecable (U+202F) entre les milliers
    expect(d.alert?.text).toContain('3 900');
  });

  it('continue a afficher la page si une partie echoue', async () => {
    api['alerts'].mockReturnValue(throwError(() => new Error('503')));

    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.alert).toBeNull();
    expect(d.failedParts).toEqual(['les alertes']);
    expect(d.today?.steps).toBe(3240);
  });
});
