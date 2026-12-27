import { describe, expect, it } from 'vitest';
import { toInsights } from './health-profile.data';

describe('toInsights (tendances et alertes de Health Profile)', () => {
  it('classe la variation en hausse, baisse ou stable (seuil 2 %)', () => {
    const { trends } = toInsights(
      [
        { type: 'WEIGHT', averageValue: 72.46, variation: 4.4, period: '30 jours' },
        { type: 'GLYCEMIA', averageValue: 1.1, variation: -3, period: '30 jours' },
        { type: 'BLOOD_PRESSURE', averageValue: 13, variation: 1.5, period: '30 jours' },
      ],
      [],
    );
    expect(trends.map((t) => t.direction)).toEqual(['up', 'down', 'stable']);
    expect(trends[0].change).toBe('en hausse de 4 %');
    expect(trends[0].average).toBe('72,5 kg');
    expect(trends[2].change).toBe('stable');
  });

  it('ignore une tendance sans moyenne et trie les alertes de la plus recente a la plus ancienne', () => {
    const insights = toInsights(
      [{ type: 'WEIGHT', averageValue: null, variation: null, period: '30 jours' }],
      [
        { id: 1, message: 'ancienne', detectedAt: '2026-12-01T08:00:00' },
        { id: 2, message: 'recente', detectedAt: '2026-12-20T08:00:00' },
      ],
    );
    expect(insights.trends).toEqual([]);
    expect(insights.alerts.map((a) => a.id)).toEqual([2, 1]);
  });
});
