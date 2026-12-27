import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../auth/auth.service';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../config/app-config';
import { AccountLinkService } from './account-link.service';

describe('AccountLinkService', () => {
  const followed = signal<string | null>(null);

  function setup(): { service: AccountLinkService; http: HttpTestingController } {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: AuthService, useValue: { followedUserId: followed } },
      ],
    });
    return { service: TestBed.inject(AccountLinkService), http: TestBed.inject(HttpTestingController) };
  }

  it('un proche valide relie son compte une seule fois, et une erreur de MS5 est ignoree', () => {
    followed.set('senior-1');
    const { service, http } = setup();
    service.linkOnce();
    service.linkOnce();
    const req = http.expectOne((r) => r.method === 'POST' && r.url.endsWith('/api/contacts/link-my-account'));
    req.flush(null, { status: 404, statusText: 'Not Found' });
    http.verify();
  });

  it('une personne retraitee ne fait aucun appel', () => {
    followed.set(null);
    const { service, http } = setup();
    service.linkOnce();
    http.verify();
  });
});
