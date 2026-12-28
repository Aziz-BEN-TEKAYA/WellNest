import { deName } from './french';

describe('Élision de « de » devant un prénom', () => {
  it('élide devant une voyelle, même accentuée', () => {
    expect(deName('Aicha Sassi')).toBe("d'Aicha Sassi");
    expect(deName('Ines')).toBe("d'Ines");
    expect(deName('Émna')).toBe("d'Émna");
  });

  it('garde « de » devant une consonne ou un h', () => {
    expect(deName('Mongi Trabelsi')).toBe('de Mongi Trabelsi');
    expect(deName('Habib')).toBe('de Habib');
  });
});
