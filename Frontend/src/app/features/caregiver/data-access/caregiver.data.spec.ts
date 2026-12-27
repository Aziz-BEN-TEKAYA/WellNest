import { ContactBundle, toCaregiverData } from './caregiver.data';

const NOW = new Date(2026, 11, 26, 10, 0);

function karim(overrides: Partial<ContactBundle> = {}): ContactBundle {
  return {
    contact: {
      id: 1, firstName: 'Karim', lastName: 'Aidant', relationLabel: 'Votre fils', contactType: 'FAMILY',
      caregiver: true, phone: '+21620000001', email: 'karim@wellnest.test', linkedUserId: 'aidant', active: true,
    },
    permissions: [
      { category: 'PHYSICAL_ACTIVITY', granted: true },
      { category: 'HEALTH_PROFILE', granted: false },
    ],
    visits: [
      { id: 2, contactName: 'Karim Aidant', title: 'Goûter', scheduledStart: '2026-12-30T16:00:00', location: null, status: 'PLANNED' },
      { id: 1, contactName: 'Karim Aidant', title: 'Visite de Karim', scheduledStart: '2026-12-28T15:00:00', location: 'À la maison', status: 'PLANNED' },
      { id: 3, contactName: 'Karim Aidant', title: 'Annulée', scheduledStart: '2026-12-29T15:00:00', location: null, status: 'CANCELLED' },
      { id: 4, contactName: 'Karim Aidant', title: 'Passée', scheduledStart: '2026-12-20T15:00:00', location: null, status: 'PLANNED' },
    ],
    interactions: [
      { contactName: 'Karim Aidant', interactionType: 'PHONE_CALL', occurredAt: '2026-12-25T18:15:00', durationMinutes: 20, notes: 'Appel du soir', source: 'MANUAL' },
      { contactName: 'Karim Aidant', interactionType: 'PHONE_CALL', occurredAt: '2026-12-26T09:00:00', durationMinutes: null, notes: 'Baisse de mobilite', source: 'ALERT' },
    ],
    history: [
      { category: 'PHYSICAL_ACTIVITY', action: 'GRANTED', occurredAt: '2026-12-20T10:00:00Z' },
      { category: 'HEALTH_PROFILE', action: 'REVOKED', occurredAt: '2026-12-24T10:00:00Z' },
    ],
    ...overrides,
  };
}

const amel: ContactBundle = {
  contact: {
    id: 3, firstName: 'Amel', lastName: 'Ben Salah', relationLabel: null, contactType: 'FRIEND',
    caregiver: false, phone: null, email: 'amel@exemple.tn', linkedUserId: null, active: true,
  },
  permissions: [], visits: [], interactions: [], history: [],
};

describe('toCaregiverData (réponses MS5 → page Mes proches)', () => {
  it('liste les proches, avec le lien ou à défaut la catégorie', () => {
    const { contacts } = toCaregiverData([karim(), amel], [], NOW);
    expect(contacts.map((c) => [c.name, c.relation, c.hasAccount])).toEqual([
      ['Karim', 'Votre fils', true],
      ['Amel', 'Ami ou amie', false],
    ]);
  });

  it('ne garde que les visites prévues à venir, de la plus proche à la plus lointaine', () => {
    const { visits } = toCaregiverData([karim()], [], NOW);
    expect(visits.map((v) => v.id)).toEqual([1, 2]);
    expect(visits[0].details).toBe('Lundi 28 décembre à 15 h, À la maison');
  });

  it("traduit les autorisations par catégorie (une catégorie absente vaut « non »)", () => {
    const [k, a] = toCaregiverData([karim(), amel], [], NOW).permissions;
    expect(k.granted.PHYSICAL_ACTIVITY).toBe(true);
    expect(k.granted.HEALTH_PROFILE).toBe(false);
    expect(k.granted.SLEEP_WELLNESS).toBe(false);
    expect(a.hasAccount).toBe(false);
  });

  it('montre les derniers échanges et repère ceux créés par une alerte', () => {
    const { exchanges } = toCaregiverData([karim()], [], NOW);
    expect(exchanges[0]).toEqual(expect.objectContaining({ what: 'Appel : Baisse de mobilite', automatic: true }));
    expect(exchanges[1].automatic).toBe(false);
  });

  it("résume l'historique du consentement, le plus récent d'abord", () => {
    const { history } = toCaregiverData([karim()], [], NOW);
    expect(history.map((h) => `${h.person} ${h.text}`)).toEqual([
      'Karim ne voit plus : santé',
      'Karim peut voir : activité',
    ]);
  });

  it("présente la première invitation en attente", () => {
    const invitation = toCaregiverData([], [
      { id: 9, activityTitle: 'Club de lecture', activityStart: '2026-12-30T16:00:00', activityLocation: 'Bibliothèque', organizerName: 'Karim Aidant', message: 'Viens !' },
    ], NOW).invitation;
    expect(invitation).toEqual({
      id: 9,
      title: 'Club de lecture',
      details: 'Mercredi 30 décembre à 16 h, Bibliothèque, invitation de Karim Aidant',
      message: 'Viens !',
    });
  });

  it('propose de confirmer les visites prevues deja passees (14 derniers jours)', () => {
    const { pastVisits, visits } = toCaregiverData([karim()], [], NOW);
    expect(pastVisits.map((v) => v.id)).toEqual([4]);
    expect(visits.find((v) => v.id === 1)).toMatchObject({ date: '2026-12-28', time: '15:00', location: 'À la maison' });
  });
});
