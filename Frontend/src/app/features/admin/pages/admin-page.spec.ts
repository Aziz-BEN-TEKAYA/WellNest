import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { AuthService } from '../../../core/auth/auth.service';
import { toSeniors } from '../data-access/admin.data';
import { AdminPage } from './admin-page';

const URL = 'http://localhost:8180/admin/realms/wellnest/roles/RETIREE/users';

describe('AdminPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<AdminPage>;
  const auth = { token: vi.fn().mockResolvedValue('jeton'), viewSenior: vi.fn() };
  const text = () => (fixture.nativeElement as HTMLElement).textContent ?? '';

  beforeEach(() => {
    auth.viewSenior.mockClear();
    TestBed.configureTestingModule({
      imports: [AdminPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AdminPage);
  });

  async function flush(body: object | null, status = 200): Promise<void> {
    await Promise.resolve();
    const req = http.expectOne((r) => r.url === URL);
    expect(req.request.headers.get('Authorization')).toBe('Bearer jeton');
    req.flush(body, { status, statusText: status === 200 ? 'OK' : 'Erreur' });
    await fixture.whenStable();
  }

  it('liste les seniors de Keycloak et ouvre leurs pages en lecture seule', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    await flush([
      { id: 's2', username: 'salah', firstName: 'Salah', lastName: 'Ben Ali', enabled: true },
      { id: 's1', username: 'senior', firstName: 'Fatima', lastName: 'Senior', email: 'f@wellnest.test', enabled: true },
    ]);
    expect(auth.viewSenior).toHaveBeenCalledWith(null);
    expect(text()).toContain('Fatima Senior');
    expect(text()).toContain('Salah Ben Ali');
    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('[aria-label="Consulter les pages de Fatima Senior"]')?.click();
    expect(auth.viewSenior).toHaveBeenLastCalledWith({ id: 's1', name: 'Fatima Senior' });
    expect(navigate).toHaveBeenCalledWith('/accueil');
  });

  it('403 : explique quel droit Keycloak manque', async () => {
    await flush(null, 403);
    expect(text()).toContain('view-users');
  });

  it('trie par nom et se rabat sur l identifiant sans prenom ni nom', () => {
    const list = toSeniors([
      { id: 'b', username: 'zoe', firstName: 'Zoé', lastName: 'B' },
      { id: 'a', username: 'compte-sans-nom' },
      { id: 'c', username: 'x', firstName: 'Amel', enabled: false },
    ]);
    expect(list.map((s) => s.name)).toEqual(['Amel', 'compte-sans-nom', 'Zoé B']);
    expect(list[0].enabled).toBe(false);
  });
});
