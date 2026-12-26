import { conditionMaxIntensity, conditionWarningsIn, conditionsOf, describeCondition, recognizeConditions } from './conditions';

const ids = (text: string) => recognizeConditions(text).map((r) => r.id);

describe('antécédents', () => {
  it('reconnaît les antécédents écrits librement, avec ou sans faute', () => {
    expect(ids('Diabète type 2')).toEqual(['diabete']);
    expect(ids('diabéte')).toEqual(['diabete']);
    expect(ids('tention arterielle')).toEqual(['hypertension']);
    expect(ids('HTA depuis 2015')).toEqual(['hypertension']);
    expect(ids('Opération de la hanche en 2019')).toEqual(['articulations']);
    expect(ids('Infarctus en 2018, stent')).toEqual(['coeur']);
    expect(ids('diabète et tension')).toEqual(['diabete', 'hypertension']);
  });

  it('ne reconnaît rien dans un texte sans rapport', () => {
    expect(ids('Appendicite enfant')).toEqual([]);
    expect(ids('Opération de la cataracte')).toEqual([]);
  });

  it('signale les plats concernés dans les repas', () => {
    const history = ['Diabète type 2', 'Hypertension'];
    expect(conditionWarningsIn('Miel', history)).toEqual(['Diabète : sucré']);
    expect(conditionWarningsIn('Merguez grillées', history)).toEqual(['Hypertension : salé']);
    expect(conditionWarningsIn('Soupe de légumes', history)).toEqual([]);
    expect(conditionWarningsIn('Miel', ['Arthrose du genou'])).toEqual([]);
  });

  it('garde l effort le plus prudent pour l activité', () => {
    expect(conditionMaxIntensity(['Arthrose'])).toBe('MODERATE');
    expect(conditionMaxIntensity(['Arthrose', 'Infarctus en 2018'])).toBe('LOW');
    expect(conditionMaxIntensity(['Cholestérol'])).toBeNull();
    expect(conditionsOf(['Diabète', 'diabète type 2']).length).toBe(1);
  });

  it('explique ce qui sera fait pendant la saisie', () => {
    const text = describeCondition(recognizeConditions('hypertension')[0]);
    expect(text).toContain('tension artérielle élevée');
    expect(text).toContain('merguez');
    expect(text).toContain('effort modéré au maximum');
  });
});
