import { toHealthProfile } from './health-profile.data';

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
    expect(p.record.treatments).toEqual(['Vitamine D, 1 fois par semaine']);

    const empty = toHealthProfile(profile({ antecedents: null, measurements: [], appointments: [] }), NOW);
    expect(empty.measures.every((m) => m.value === '—')).toBe(true);
    expect(empty.alert).toBeNull();
    expect(empty.record.history).toEqual([]);
  });
});
