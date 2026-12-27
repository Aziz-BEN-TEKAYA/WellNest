import { describe, expect, it } from 'vitest';
import { ApiActivity, ApiParticipation, toSocialHub } from './social-activities.data';

const NOW = new Date('2026-12-27T10:00:00');

function activity(over: Partial<ApiActivity>): ApiActivity {
  return {
    id: 1, title: 'Promenade', description: null, category: 'OUTDOOR_NATURE', type: 'OUTING', visibility: 'CATALOG',
    location: 'Parc du Belvédère', city: 'Tunis', startDateTime: '2027-01-03T15:00:00', endDateTime: '2027-01-03T17:00:00',
    maxCapacity: 10, status: 'SCHEDULED', organizerId: 'other', organizerName: 'Hiba',
    acceptedParticipationCount: 3, pendingRequestCount: 0, reviewCount: 0, ...over,
  };
}

function participation(over: Partial<ApiParticipation>): ApiParticipation {
  return {
    id: 10, activityId: 1, activityTitle: 'Promenade', activityStart: '2027-01-03T15:00:00', activityLocation: 'Parc',
    activityCity: 'Tunis', organizerName: 'Hiba', participantName: 'Fatima', origin: 'REQUEST', status: 'PENDING',
    message: null, ...over,
  };
}

const EMPTY = { upcoming: [], past: [], organized: [], participations: [], reviews: [], contacts: [] };

describe('toSocialHub', () => {
  it('affiche une sortie du catalogue avec ses places, son lieu et le libellé français', () => {
    const hub = toSocialHub({ ...EMPTY, upcoming: [activity({})] }, 'me', NOW);
    const a = hub.upcoming[0];
    expect(a.label).toBe('Sortie · Plein air et nature');
    expect(a.place).toBe('Parc du Belvédère, Tunis');
    expect(a.placesLeft).toBe(7);
    expect(a.when).toBe('Dimanche 3 janvier, 15 h – 17 h');
    expect(a.mine).toBeNull();
  });

  it('garde la participation la plus utile quand une demande a été annulée puis refaite', () => {
    const hub = toSocialHub(
      {
        ...EMPTY,
        upcoming: [activity({})],
        participations: [participation({ id: 10, status: 'CANCELLED' }), participation({ id: 11, status: 'ACCEPTED' })],
      },
      'me',
      NOW,
    );
    expect(hub.upcoming[0].mine).toEqual({ id: 11, status: 'ACCEPTED', origin: 'REQUEST' });
  });

  it('ne garde dans le passé que les sorties où la personne était inscrite ou organisatrice, avec sa note', () => {
    const past = [
      activity({ id: 1, startDateTime: '2026-12-20T15:00:00', endDateTime: '2026-12-20T17:00:00' }),
      activity({ id: 2, startDateTime: '2026-12-21T15:00:00', endDateTime: '2026-12-21T17:00:00' }),
      activity({ id: 3, organizerId: 'me', startDateTime: '2026-12-22T15:00:00', endDateTime: '2026-12-22T17:00:00' }),
    ];
    const hub = toSocialHub(
      {
        ...EMPTY,
        past,
        participations: [participation({ activityId: 1, status: 'ACCEPTED' })],
        reviews: [{ id: 5, activityId: 1, authorName: 'Fatima', mine: true, rating: 4, comment: null }],
      },
      'me',
      NOW,
    );
    expect(hub.past.map((a) => a.id)).toEqual([1, 3]);
    expect(hub.past[0].myRating).toBe(4);
    expect(hub.past[1].iOrganize).toBe(true);
  });

  it('liste les invitations en attente et à venir, et les sorties que j’organise sans les annulées', () => {
    const hub = toSocialHub(
      {
        ...EMPTY,
        organized: [activity({ id: 4, organizerId: 'me' }), activity({ id: 5, organizerId: 'me', status: 'CANCELLED' })],
        participations: [
          participation({ id: 20, origin: 'INVITATION', status: 'PENDING', message: 'Viens !' }),
          participation({ id: 21, origin: 'INVITATION', status: 'ACCEPTED' }),
          participation({ id: 22, origin: 'INVITATION', status: 'PENDING', activityStart: '2026-12-01T10:00:00' }),
        ],
        contacts: [
          { id: 7, firstName: 'Hiba', lastName: 'Ben Youssef', relationLabel: 'Fille', active: true },
          { id: 8, firstName: 'Ancien', lastName: 'Contact', relationLabel: null, active: false },
        ],
      },
      'me',
      NOW,
    );
    expect(hub.invitations.map((i) => i.id)).toEqual([20]);
    expect(hub.invitations[0].details).toBe('Dimanche 3 janvier à 15 h, Parc, Tunis, invitation de Hiba');
    expect(hub.organized.map((a) => a.id)).toEqual([4]);
    expect(hub.contacts).toEqual([{ id: 7, name: 'Hiba Ben Youssef (Fille)' }]);
  });
});
