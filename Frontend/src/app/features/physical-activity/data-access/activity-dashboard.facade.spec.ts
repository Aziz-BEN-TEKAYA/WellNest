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
      // Par defaut MS2 ne repond pas aux recommandations : les idees locales servent de secours.
      dailyRecommendation: vi.fn(() => throwError(() => new Error('503'))),
      statsByCategory: vi.fn(() => of([])),
      sedentaryPeriods: vi.fn(() => of([])),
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

  it('prend les idees calculees par MS2 avec la note moyenne des avis', async () => {
    api['dailyRecommendation'] = vi.fn(() => of({
      userId: '1', date: '2026-11-25', maxIntensity: 'LOW', healthStatus: null,
      reasons: ['nuit difficile signalée'],
      activities: [{ id: 9, name: 'Marche nordique', intensity: 'LOW', categoryId: 1, categoryName: 'Marche', averageRating: 4.25, reviewCount: 4 }],
    }));
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.ideasFromServer).toBe(true);
    expect(d.ideas).toEqual([{ id: 9, name: 'Marche nordique', effortLabel: 'Marche, effort doux', description: null, rating: '4,3 sur 5 (4 avis)' }]);
    expect(d.ideasSubtitle).toBe("Choisies pour aujourd'hui : nuit difficile signalée.");
  });

  it('calcule la serie de jours actifs, la semaine et le bilan par activite', async () => {
    api['statsByCategory'] = vi.fn(() => of([
      { categoryId: 2, categoryName: 'Gym douce', sessionCount: 2, totalMinutes: 50, totalDistanceMeters: null, averageEffort: 3 },
      { categoryId: 1, categoryName: 'Marche', sessionCount: 6, totalMinutes: 150, totalDistanceMeters: 12400, averageEffort: 4 },
    ]));
    api['sessions'] = vi.fn(() => of([
      { id: 1, userId: '1', activityTypeId: 2, activityTypeName: 'Marche lente', categoryName: 'Marche', intensity: 'LOW',
        startTime: '2026-11-24T10:00:00', endTime: null, durationMinutes: 30, distanceMeters: 0, perceivedEffort: 3, notes: null,
        source: 'MANUAL', feedbackRating: 4, feedbackComment: 'Agréable', feedbackRecommended: true },
    ]));
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    // Aujourd'hui 3 240 < 4 000 (journee pas finie) ; hier 5 100 ; avant-hier rien.
    expect(d.streak).toEqual({ days: 1, threshold: 4000 });
    expect(d.weekProgress).toEqual({ minutes: 126, minutesGoal: 150, minutesGoalIsDefault: true, sessions: 1, sessionsGoal: null });
    expect(d.byCategory.lines.map((l) => [l.name, l.minutes, l.km])).toEqual([['Marche', 150, 12.4], ['Gym douce', 50, 0]]);
    expect(d.byCategory.bars[0]).toEqual({ label: 'Marche', value: 150, display: '2 h 30' });
    expect(d.recent[0].feedback).toEqual({ rating: 4, comment: 'Agréable', recommended: true });
  });

  it('ne garde que les moments assis d une heure ou plus', async () => {
    api['sedentaryPeriods'] = vi.fn(() => of([
      { id: 1, userId: '1', startTime: '2026-11-24T14:00:00', endTime: '2026-11-24T16:30:00', durationMinutes: 150 },
      { id: 2, userId: '1', startTime: '2026-11-25T09:00:00', endTime: '2026-11-25T09:40:00', durationMinutes: 40 },
    ]));
    const d = await firstValueFrom(TestBed.inject(ActivityDashboardFacade).load(TODAY));

    expect(d.sitting).toMatchObject([{ id: 1, day: 'Hier', hours: '14 h – 16 h 30', minutes: 150 }]);
    expect(d.sitting[0].end > d.sitting[0].start).toBe(true);
  });
});
