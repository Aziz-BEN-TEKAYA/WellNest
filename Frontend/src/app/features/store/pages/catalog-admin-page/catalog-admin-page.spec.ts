import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../../core/config/app-config';
import { CatalogAdminPage } from './catalog-admin-page';

const BASE = `${DEFAULT_APP_CONFIG.apiBaseUrl}/api/v1/store`;
const product = (id: number, name: string, stock: number) => ({
  id, name, description: null, price: 30, stock, image: null, weightKg: null, widthCm: null, heightCm: null, depthCm: null,
  foldedWidthCm: null, minimumDoorWidthCm: null, material: null, warrantyMonths: null, maxLoadKg: null,
  installationRequired: false, usageDuration: 'BOTH', categoryId: 1, categoryName: 'Mobilité', obstacles: [], needs: ['WALKING'],
});

describe('CatalogAdminPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<CatalogAdminPage>;
  const el = () => fixture.nativeElement as HTMLElement;
  const button = (label: string) => [...el().querySelectorAll('button')].find((b) => b.textContent?.includes(label) || b.getAttribute('aria-label') === label)!;

  function flushCatalog(): void {
    http.expectOne((r) => r.url === `${BASE}/products`).flush([product(1, 'Canne simple', 8), product(2, 'Déambulateur', 0)]);
    http.expectOne(`${BASE}/categories`).flush([{ id: 1, name: 'Mobilité', description: null }, { id: 2, name: 'Cuisine', description: null }]);
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CatalogAdminPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(), { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CatalogAdminPage);
    flushCatalog();
  });

  afterEach(() => http.verify());

  it('liste les produits, ruptures en premier, et bloque la suppression d une categorie non vide', () => {
    const rows = [...el().querySelectorAll('tbody th')].map((th) => th.firstChild?.textContent?.trim());
    expect(rows).toEqual(['Déambulateur', 'Canne simple']);
    expect(el().textContent).toContain('Rupture');
    expect((button('Supprimer la catégorie Mobilité') as HTMLButtonElement).disabled).toBe(true);
    expect((button('Supprimer la catégorie Cuisine') as HTMLButtonElement).disabled).toBe(false);
  });

  it('ajoute du stock puis recharge le catalogue', () => {
    button('Réception : Canne simple').click();
    const req = http.expectOne(`${BASE}/products/1/stock`);
    expect(req.request.body).toEqual({ delta: 1 });
    req.flush(product(1, 'Canne simple', 9));
    flushCatalog();
    expect(el().textContent).toContain('ajouté(s) au stock');
  });

  it('refuse un nouveau produit sans nom, puis l envoie une fois complet', () => {
    button('Nouveau produit').click();
    fixture.detectChanges();
    const form = el().querySelector('form.product-form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    expect(el().textContent).toContain('Indiquez le nom du produit.');

    const set = (id: string, value: string) => {
      const input = el().querySelector(`#${id}`) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    set('p-name', 'Barre d’appui');
    set('p-price', '45.5');
    set('p-stock', '6');
    form.dispatchEvent(new Event('submit'));
    const req = http.expectOne(`${BASE}/products`);
    expect(req.request.method).toBe('POST');
    // Categorie par defaut : la premiere par ordre alphabetique (Cuisine)
    expect(req.request.body).toMatchObject({ name: 'Barre d’appui', price: 45.5, stock: 6, categoryId: 2 });
    req.flush(product(3, 'Barre d’appui', 6));
    flushCatalog();
    expect(el().querySelector('form.product-form')).toBeNull();
  });
});
