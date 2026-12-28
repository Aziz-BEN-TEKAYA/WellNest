import { TestBed } from '@angular/core/testing';
import { CurrentUserService } from '../../core/services/current-user.service';
import { ViewerTextPipe, thirdPerson } from './viewer-text.pipe';

describe('Texte vu par un proche', () => {
  it('met le premier possessif a la troisieme personne', () => {
    expect(thirdPerson('Mon activité')).toBe('Son activité');
    expect(thirdPerson('Ma santé')).toBe('Sa santé');
    expect(thirdPerson('Mes repas d’aujourd’hui')).toBe('Ses repas d’aujourd’hui');
    expect(thirdPerson('Vos cinq dernières activités')).toBe('Ses cinq dernières activités');
    expect(thirdPerson('Monter les escaliers')).toBe('Monter les escaliers');
    expect(thirdPerson('Repas et eau')).toBe('Repas et eau');
  });

  const pipeFor = (viewer: boolean) => {
    TestBed.configureTestingModule({
      providers: [ViewerTextPipe, { provide: CurrentUserService, useValue: { viewsFollowedSenior: () => viewer } }],
    });
    return TestBed.inject(ViewerTextPipe);
  };

  it('laisse le texte tel quel pour la personne retraitee', () => {
    expect(pipeFor(false).transform('Mes pas', 'Ses pas !')).toBe('Mes pas');
  });

  it('adapte le texte pour un proche, avec ou sans texte de remplacement', () => {
    const pipe = pipeFor(true);
    expect(pipe.transform('Mes pas')).toBe('Ses pas');
    expect(pipe.transform('Votre résumé du jour', 'Son résumé du jour')).toBe('Son résumé du jour');
  });
});
