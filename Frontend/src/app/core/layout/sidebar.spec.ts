import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../config/app-config';
import { FEATURES } from '../navigation/feature-registry';
import { Sidebar } from './sidebar';

describe('Sidebar', () => {
  it('affiche un lien par fonctionnalite du registre', async () => {
    TestBed.configureTestingModule({ imports: [Sidebar], providers: [provideRouter([]), { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG }] });
    const fixture = TestBed.createComponent(Sidebar);
    await fixture.whenStable();

    const links = Array.from(fixture.nativeElement.querySelectorAll('nav a') as NodeListOf<HTMLAnchorElement>);
    // Mode demonstration = un senior : l'Administration (reservee a ADMIN) n'apparait pas.
    expect(links.map((a) => a.textContent?.trim())).toEqual(FEATURES.filter((f) => !f.roles).map((f) => f.label));
    expect(links.map((a) => a.textContent?.trim())).not.toContain('Administration');
    expect(links[2].getAttribute('href')).toBe('/activite');
  });
});
