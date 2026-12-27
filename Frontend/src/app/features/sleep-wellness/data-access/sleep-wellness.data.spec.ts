import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { SleepWellness, SleepWellnessDataService, dueReminders, formatClock, formatDuration, formatReminderTime, nightTimes } from './sleep-wellness.data';

describe('Sommeil et humeur : utilitaires', () => {
  it('place le coucher la veille quand il est apres le reveil', () => {
    const day = new Date(2026, 11, 26);
    expect(nightTimes('23:15', '06:45', day)).toEqual({ bedtime: '2026-12-25T23:15:00', wakeupTime: '2026-12-26T06:45:00' });
    expect(nightTimes('00:30', '07:00', day)).toEqual({ bedtime: '2026-12-26T00:30:00', wakeupTime: '2026-12-26T07:00:00' });
  });

  it('affiche durees et heures simplement', () => {
    expect(formatDuration(430)).toBe('7 h 10');
    expect(formatDuration(420)).toBe('7 h');
    expect(formatClock('2026-12-25T23:05:00')).toBe('23 h 05');
    expect(formatClock('2026-12-26T07:00:00')).toBe('7 h');
  });
});

describe('Rappels a afficher', () => {
  const day = (over: Partial<SleepWellness> = {}): SleepWellness => ({
    nights: [], mood: null, stress: null, relaxations: [],
    reminders: [
      { id: 1, reminderType: 'SLEEP_LOG', reminderTime: '08:00:00', enabled: true },
      { id: 2, reminderType: 'MOOD_LOG', reminderTime: '10:00:00', enabled: true },
      { id: 3, reminderType: 'STRESS_LOG', reminderTime: '09:00:00', enabled: false },
    ],
    ...over,
  });

  it("ne montre que les rappels actifs, dont l'heure est passee et la saisie pas faite", () => {
    const at9 = new Date(2026, 11, 26, 9, 0);
    expect(dueReminders(day(), at9).map((r) => r.id)).toEqual([1]);
    expect(dueReminders(day(), new Date(2026, 11, 26, 11, 0)).map((r) => r.id)).toEqual([1, 2]);
    const noted = day({ nights: [{ id: 9, sleepDate: '2026-12-26' } as SleepWellness['nights'][number]] });
    expect(dueReminders(noted, at9)).toEqual([]);
  });

  it('affiche l heure simplement', () => {
    expect(formatReminderTime('08:00:00')).toBe('8 h');
    expect(formatReminderTime('21:30:00')).toBe('21 h 30');
  });
});

describe('SleepWellnessDataService (MS4)', () => {
  let service: SleepWellnessDataService;
  let http: HttpTestingController;
  const base = `${DEFAULT_APP_CONFIG.apiBaseUrl}/api/v1/sleep-wellness`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: CurrentUserService, useValue: { userId: () => 'fatima', viewsFollowedSenior: () => false } },
      ],
    });
    service = TestBed.inject(SleepWellnessDataService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('charge la semaine avec l en-tete X-User-Id', () => {
    let result: unknown;
    service.load(new Date(2026, 11, 26, 9, 0)).subscribe((r) => (result = r));
    const nights = http.expectOne((r) => r.url === `${base}/sleep-records`);
    expect(nights.request.headers.get('X-User-Id')).toBe('fatima');
    expect(nights.request.params.get('from')).toBe('2026-12-20');
    expect(nights.request.params.get('to')).toBe('2026-12-26');
    nights.flush({ content: [{ id: 1, sleepDate: '2026-12-26', durationMinutes: 430 }] });
    const mood = http.expectOne((r) => r.url === `${base}/mood-entries`);
    expect(mood.request.params.get('from')).toBe('2026-12-26');
    mood.flush({ content: [{ id: 4, moodLevel: 'GOOD', recordedAt: '2026-12-26T08:00:00' }] });
    http.expectOne((r) => r.url === `${base}/stress-entries`).flush({ content: [] });
    http.expectOne((r) => r.url === `${base}/wellness-activities`).flush({ content: [] });
    http.expectOne(`${base}/wellness-reminders`).flush([
      { id: 2, reminderType: 'MOOD_LOG', reminderTime: '10:00:00', enabled: true },
      { id: 1, reminderType: 'SLEEP_LOG', reminderTime: '08:00:00', enabled: true },
    ]);
    expect(result).toMatchObject({ mood: { moodLevel: 'GOOD' }, stress: null, relaxations: [], reminders: [{ id: 1 }, { id: 2 }] });
  });

  it('cree, met en pause et supprime un rappel', () => {
    service.addReminder('SLEEP_LOG', '08:30').subscribe();
    const created = http.expectOne(`${base}/wellness-reminders`);
    expect(created.request.method).toBe('POST');
    expect(created.request.headers.get('X-User-Id')).toBe('fatima');
    expect(created.request.body).toEqual({ reminderType: 'SLEEP_LOG', reminderTime: '08:30:00', enabled: true });
    created.flush({});
    service.updateReminder({ id: 3, reminderType: 'MOOD_LOG', reminderTime: '10:00:00', enabled: true }, { enabled: false }).subscribe();
    const paused = http.expectOne(`${base}/wellness-reminders/3`);
    expect(paused.request.method).toBe('PUT');
    expect(paused.request.body).toEqual({ reminderType: 'MOOD_LOG', reminderTime: '10:00:00', enabled: false });
    paused.flush({});
    service.deleteReminder(3).subscribe();
    expect(http.expectOne(`${base}/wellness-reminders/3`).request.method).toBe('DELETE');
  });

  it("modifie l'humeur du jour au lieu d'en creer une deuxieme", () => {
    service.saveMood('BAD', { id: 4, moodLevel: 'GOOD', recordedAt: '2026-12-26T08:00:00' }).subscribe();
    const req = http.expectOne(`${base}/mood-entries/4`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ moodLevel: 'BAD', recordedAt: '2026-12-26T08:00:00' });
    req.flush({});
    service.saveStress(3, null).subscribe();
    const stress = http.expectOne(`${base}/stress-entries`);
    expect(stress.request.method).toBe('POST');
    expect(stress.request.body.stressLevel).toBe(3);
    stress.flush({});
  });
});
