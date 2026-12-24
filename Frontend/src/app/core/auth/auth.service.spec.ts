import { TestBed } from '@angular/core/testing';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../config/app-config';
import { CurrentUserService } from '../services/current-user.service';
import { AuthService, WellNestRole } from './auth.service';

/** Quelles donnees affiche l'application selon la personne connectee. */
describe('AuthService : senior suivi', () => {
  let auth: AuthService;
  let user: CurrentUserService;

  function loggedAs(roles: WellNestRole[], followedUserId: string | null): void {
    // readProfile() lit le token Keycloak ; ici on remplit directement le profil qu'il produirait.
    (auth as unknown as { _profile: { set: (p: object) => void } })._profile.set({
      id: 'moi', firstName: 'Karim', fullName: 'Karim Aidant', roles, followedUserId,
    });
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [{ provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG }] });
    auth = TestBed.inject(AuthService);
    user = TestBed.inject(CurrentUserService);
  });

  it('un senior voit ses propres donnees', () => {
    loggedAs(['RETIREE'], null);
    expect(user.userId()).toBe('moi');
    expect(user.viewsFollowedSenior()).toBe(false);
  });

  it('un aidant voit les donnees du senior qu il accompagne', () => {
    loggedAs(['CAREGIVER'], 'senior-1');
    expect(user.userId()).toBe('senior-1');
    expect(user.viewsFollowedSenior()).toBe(true);
    expect(user.firstName()).toBe('Karim');
  });

  it('un specialiste voit les donnees du senior qu il suit', () => {
    loggedAs(['SPECIALIST'], 'senior-1');
    expect(user.userId()).toBe('senior-1');
  });

  it('un senior ne peut pas voir les donnees d un autre, meme avec la claim', () => {
    loggedAs(['RETIREE'], 'senior-1');
    expect(user.userId()).toBe('moi');
  });

  it('un aidant sans senior rattache voit ses propres donnees', () => {
    loggedAs(['CAREGIVER'], null);
    expect(user.userId()).toBe('moi');
  });

  it('mode demonstration : l utilisateur de demonstration', () => {
    expect(user.userId()).toBe(DEFAULT_APP_CONFIG.demoUser.id);
  });
});
