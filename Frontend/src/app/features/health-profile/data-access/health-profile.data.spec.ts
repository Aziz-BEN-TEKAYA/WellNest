import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { HealthProfileDataService, toHealthProfile } from './health-profile.data';

const NOW = new Date(2026, 11, 24, 10, 0);

function profile(overrides: object = {}) {
  return {
    id: 7,
    userId: 'fatima',
    antecedents: 'Tension élevée depuis 2015\nOpération du genou en 2019',
    allergies: [{ id: 1, name: 'Arachide' }],
    treatments: [{ id: 1, name: 'Vitamine D', dosage: '1 fois par semaine' }],
    appointments: [
      { id: 2, dateTime: '2026-12-31T09:00:00', doctorName: 'Laboratoire', reason: 'Prise de sang', reminderSent: false },
      { id: 1, dateTime: '2026-12-25T10:30:00', doctorName: 'Médecin généraliste', reason: null, reminderSent: true },
      { id: 3, dateTime: '2026-12-01T10:30:00', doctorName: 'Ancien', reason: null, reminderSent: true },
    ],
    measurements: [
      { id: 1, type: 'WEIGHT', value: 80, unit: 'kg', timestamp: '2026-12-10T07:30:00', status: 'STABLE', alerts: [] },
      { id: 2, type: 'WEIGHT', value: 82.5, unit: 'kg', timestamp: '2026-12-23T07:30:00', status: 'STABLE', alerts: [] },
      { id: 3, type: 'GLYCEMIA', value: 1.12, unit: 'g/L', timestamp: '2026-12-23T07:45:00', status: 'TO_WATCH', alerts: [] },
      { id: 4, type: 'BLOOD_PRESSURE', value: 12.5, unit: 'cmHg', timestamp: '2026-12-24T08:00:00', status: 'STABLE', alerts: [] },
      { id: 5, type: 'BLOOD_PRESSURE', value: 13, unit: 'cmHg', timestamp: '2026-12-22T08:00:00', status: 'STABLE', alerts: [] },
    ],
    ...overrides,
  } as Parameters<typeof toHealthProfile>[0];
}

describe('toHealthProfile (réponse MS3 → page Ma santé)', () => {
  it('affiche la dernière mesure de chaque type avec son statut', () => {
    const [tension, poids, glycemie] = toHealthProfile(profile(), NOW).measures;
    expect(tension.value).toBe('12,5 cmHg');
    expect(tension.caption).toBe("Aujourd'hui à 8 h");
    expect(poids.value).toBe('82,5 kg');
    expect(poids.caption).toBe('Hier à 7 h 30');
    expect(glycemie.status).toBe('warn');
    expect(glycemie.statusLabel).toBe('À surveiller');
  });

  it("signale une mesure à surveiller de moins de 7 jours, sans poser de diagnostic", () => {
    const alert = toHealthProfile(profile(), NOW).alert;
    expect(alert?.title).toContain('Glycémie');
    expect(alert?.text).toContain('1,12 g/L');
    expect(alert?.text).toContain('ne pose pas de diagnostic');
  });

  it('range la tension par jour, la plus récente en dernier', () => {
    const week = toHealthProfile(profile(), NOW).bloodPressureWeek;
    expect(week.map((r) => r.value)).toEqual(['13', '12,5']);
    expect(week[1].day).toBe("Aujourd'hui");
  });

  it('ne garde que les rendez-vous à venir, dans l’ordre', () => {
    const rdv = toHealthProfile(profile(), NOW).appointments;
    expect(rdv.map((r) => r.id)).toEqual([1, 2]);
    expect(rdv[0].reminder).toBe('Rappel envoyé');
    expect(rdv[1].details).toContain('Prise de sang');
  });

  it('remplit le dossier et gère un profil vide', () => {
    const p = toHealthProfile(profile(), NOW);
    expect(p.record.history).toEqual(['Tension élevée depuis 2015', 'Opération du genou en 2019']);
    expect(p.record.treatments).toMatchObject([{ id: 1, label: 'Vitamine D, 1 fois par semaine', name: 'Vitamine D' }]);
    expect(p.record.allergies).toEqual([{ id: 1, label: 'Arachide' }]);

    const empty = toHealthProfile(profile({ antecedents: null, measurements: [], appointments: [] }), NOW);
    expect(empty.measures.every((m) => m.value === '—')).toBe(true);
    expect(empty.alert).toBeNull();
    expect(empty.record.history).toEqual([]);
  });
});

describe('HealthProfileDataService : Mon dossier', () => {
  let http: HttpTestingController;
  let data: HealthProfileDataService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: CurrentUserService, useValue: { userId: () => 'fatima', viewsFollowedSenior: () => false } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    data = TestBed.inject(HealthProfileDataService);
  });

  afterEach(() => http.verify());

  it('ajoute et retire une allergie et un traitement (MS3)', () => {
    data.addAllergy(7, 'Pénicilline').subscribe();
    const a = http.expectOne((r) => r.url === '/api/health/allergies');
    expect(a.request.method).toBe('POST');
    expect(a.request.params.get('profileId')).toBe('7');
    expect(a.request.body).toEqual({ name: 'Pénicilline' });
    a.flush({});

    data.addTreatment(7, 'Vitamine D', '', '2026-12-01', null).subscribe();
    const t = http.expectOne((r) => r.url === '/api/health/treatments');
    expect(t.request.body).toEqual({ name: 'Vitamine D', dosage: null, startDate: '2026-12-01', endDate: null });
    t.flush({});

    data.deleteAllergy(3).subscribe();
    const del = http.expectOne('/api/health/allergies/3');
    expect(del.request.method).toBe('DELETE');
    del.flush(null);
  });

  it('enregistre les antécédents comme un texte du profil, un par ligne', () => {
    const p = toHealthProfile(profile(), NOW);
    data.saveHistory(p, [...p.record.history, 'Cataracte opérée en 2022']).subscribe();
    const req = http.expectOne('/api/health/profiles/7');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({
      userId: 'fatima',
      antecedents: 'Tension élevée depuis 2015\nOpération du genou en 2019\nCataracte opérée en 2022',
    });
    req.flush({});

    data.saveHistory(p, []).subscribe();
    expect(http.expectOne('/api/health/profiles/7').request.body.antecedents).toBeNull();
  });
});
