import { describe, expect, it } from 'vitest';
import { ApiParticipationAnalysis, toSocialAnalysis } from './social-activities.data';

function analysis(over: Partial<ApiParticipationAnalysis>): ApiParticipationAnalysis {
  return {
    id: 1, periodStart: '2026-11-27', periodEnd: '2026-12-27', windowDays: 30,
    interactionCount: 4, visitCount: 2, activityCount: 1, baselineAverage: 6, variationPercent: -33.3,
    trend: 'DECREASING', quality: 'COMPLETE', computedAt: '2026-12-27T09:00:00Z', note: null, ...over,
  };
}

describe('toSocialAnalysis (analyse de participation de MS5)', () => {
  it('annonce une baisse avec son pourcentage arrondi', () => {
    const a = toSocialAnalysis(analysis({}));
    expect(a.tone).toBe('down');
    expect(a.text).toContain('33 %');
    expect(a.counts).toEqual({ interactions: 4, visits: 2, activities: 1 });
    expect(a.partial).toBe(false);
  });

  it('signale un historique insuffisant ou partiel', () => {
    expect(toSocialAnalysis(analysis({ trend: 'INSUFFICIENT_DATA', variationPercent: null })).tone).toBe('unknown');
    expect(toSocialAnalysis(analysis({ trend: 'STABLE', quality: 'PARTIAL' })).partial).toBe(true);
  });
});
