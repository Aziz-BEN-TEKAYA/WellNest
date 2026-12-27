import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { AuthService } from '../../../core/auth/auth.service';
import { toSeniors } from '../data-access/admin.data';
import { AdminPage } from './admin-page';

const ROLES_URL = 'http://localhost:8180/admin/realms/wellnest/roles/';

describe('AdminPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<AdminPage>;
  const auth = { token: vi.fn().mockResolvedValue('jeton'), viewSenior: vi.fn(), userId: () => 'admin-id' };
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

  /** Repond a la liste des membres de chaque role (RETIREE si le role n'est pas precise). */
  async function flush(body: object | null, status = 200, byRole: Record<string, object[]> = {}): Promise<void> {
    await Promise.resolve();
    const reqs = http.match((r) => r.url.startsWith(ROLES_URL));
    expect(reqs.map((r) => r.request.url.slice(ROLES_URL.length))).toEqual([
      'RETIREE/users', 'default-roles-wellnest/users', 'CAREGIVER/users', 'SPECIALIST/users', 'ADMIN/users',
    ]);
    for (const req of reqs) {
      expect(req.request.headers.get('Authorization')).toBe('Bearer jeton');
      const role = req.request.url.slice(ROLES_URL.length).split('/')[0];
      if (req.cancelled) continue;
      req.flush(role === 'RETIREE' ? body : status === 200 ? (byRole[role] ?? []) : null, { status, statusText: status === 200 ? 'OK' : 'Erreur' });
    }
    await fixture.whenStable();
  }

  it('liste les seniors de Keycloak et ouvre leurs pages en lecture seule', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    await flush([
      { id: 's2', username: 'salah', firstName: 'Salah', lastName: 'Ben Ali', enabled: true,
        attributes: { accountType: ['AIDANT'], followedEmail: ['f@wellnest.test'] } },
      { id: 's1', username: 'senior', firstName: 'Fatima', lastName: 'Senior', email: 'f@wellnest.test', enabled: true },
    ]);
    expect(auth.viewSenior).toHaveBeenCalledWith(null);
    expect(text()).toContain('Fatima Senior');
    expect(text()).toContain('Salah Ben Ali');
    expect(text().replace(/\s+/g, ' ')).toContain('Se déclare proche aidant(e) (accompagne f@wellnest.test)');
    expect(text().match(/Se déclare/g)).toHaveLength(1);
    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('[aria-label="Consulter les pages de Fatima Senior"]')?.click();
    expect(auth.viewSenior).toHaveBeenLastCalledWith({ id: 's1', name: 'Fatima Senior' });
    expect(navigate).toHaveBeenCalledWith('/accueil');
  });

  it('ajoute les comptes crees par l inscription (role par defaut) et retire ceux passes aidant', async () => {
    await flush([{ id: 's1', username: 'senior', firstName: 'Fatima', lastName: 'Senior' }], 200, {
      'default-roles-wellnest': [
        { id: 's1', username: 'senior', firstName: 'Fatima', lastName: 'Senior' },
        { id: 'n1', username: 'nouveau', firstName: 'Nadia', lastName: 'Trabelsi' },
        { id: 'k1', username: 'karim', firstName: 'Karim', lastName: 'Aidant' },
      ],
      CAREGIVER: [{ id: 'k1', username: 'karim' }],
    });
    expect(text()).toContain('Nadia Trabelsi');
    expect(text()).not.toContain('Karim Aidant');
    expect(text().match(/Fatima Senior/g)).toHaveLength(1);
  });

  it('valide un proche aidant : role CAREGIVER, role de retraite retire, lien vers la personne accompagnee', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    await flush([
      { id: 'a1', username: 'aziz', firstName: 'Aziz', lastName: 'Ben Tekaya', email: 'aziz@wellnest.test' },
    ], 200, {
      'default-roles-wellnest': [{ id: 'h1', username: 'hiba', firstName: 'Hiba', lastName: 'B',
        attributes: { accountType: ['AIDANT'], followedEmail: ['Aziz@wellnest.test'] } }],
    });
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector<HTMLSelectElement>('.validate select')?.value).toBe('a1');
    el.querySelector<HTMLButtonElement>('.validate button')?.click();
    await Promise.resolve();
    await Promise.resolve();

    const realm = 'http://localhost:8180/admin/realms/wellnest';
    http.expectOne(`${realm}/roles/CAREGIVER`).flush({ id: 'r-cg', name: 'CAREGIVER' });
    http.expectOne(`${realm}/users/h1/role-mappings/realm`).flush([{ id: 'r-def', name: 'default-roles-wellnest' }]);
    http.expectOne((r) => r.method === 'GET' && r.url === `${realm}/users/h1`).flush({ id: 'h1', username: 'hiba', attributes: { accountType: ['AIDANT'] } });
    const post = http.expectOne((r) => r.method === 'POST');
    expect(post.request.body).toEqual([{ id: 'r-cg', name: 'CAREGIVER' }]);
    post.flush(null);
    const del = http.expectOne((r) => r.method === 'DELETE');
    expect(del.request.body).toEqual([{ id: 'r-def', name: 'default-roles-wellnest' }]);
    del.flush(null);
    const put = http.expectOne((r) => r.method === 'PUT');
    expect(put.request.body.attributes).toEqual({ accountType: ['AIDANT'], followedUserId: ['a1'] });
    put.flush(null);
    await flush([]);
    expect(text()).toContain('Hiba B est maintenant proche aidant(e) de Aziz Ben Tekaya');
  });

  it('403 : explique quel droit Keycloak manque', async () => {
    await flush(null, 403);
    expect(text()).toContain('view-users');
  });

  it('un professionnel de sante est signale sans numero (il ne pourrait pas etre verifie)', () => {
    const [pro] = toSeniors([{ id: 'p', username: 'leila', attributes: { accountType: ['PROFESSIONNEL'], professionalNumber: ['123'] } }]);
    expect(pro.declared).toEqual({ kind: 'PROFESSIONNEL', label: 'professionnel(le) de santé', detail: null, followedEmail: null });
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
