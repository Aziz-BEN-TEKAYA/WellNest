import { describe, expect, it } from 'vitest';
import { describeAudit } from './audit-journal';

describe('describeAudit', () => {
  it('traduit les operations enregistrees par l aspect AOP en phrases', () => {
    expect(describeAudit({ action: 'createSession', resource: 'ActivitySession' })).toBe('a ajouté une séance');
    expect(describeAudit({ action: 'updateGoal', resource: 'ActivityGoal' })).toBe('a modifié un objectif');
    expect(describeAudit({ action: 'deleteRestriction', resource: 'ActivityRestriction' })).toBe('a supprimé une consigne');
    expect(describeAudit({ action: 'giveFeedback', resource: 'ActivitySession' })).toBe('a donné son avis sur une séance');
    expect(describeAudit({ action: 'changeStatus', resource: 'MobilityAlert' })).toBe('a changé le statut d’alerte de mobilité');
  });
});
