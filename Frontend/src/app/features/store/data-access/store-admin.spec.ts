import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { emptyProduct, nextDeliveryStep, optionalNumber, productInputError, toProductInput } from './store-admin';
import { StoreApiService } from './store-api.service';
import { Product } from './store.models';

describe('Administration de la boutique : regles', () => {
  it('fait avancer une commande payee une etape a la fois', () => {
    expect(nextDeliveryStep('PAID')?.status).toBe('PREPARING');
    expect(nextDeliveryStep('PREPARING')?.status).toBe('SHIPPED');
    expect(nextDeliveryStep('SHIPPED')?.status).toBe('DELIVERED');
    expect(nextDeliveryStep('DELIVERED')).toBeNull();
    expect(nextDeliveryStep('PENDING')).toBeNull();
    expect(nextDeliveryStep('CANCELLED')).toBeNull();
  });

  it('controle le formulaire produit avant envoi', () => {
    const ok = { ...emptyProduct(2), name: 'Canne', price: 25, stock: 3 };
    expect(productInputError(ok)).toBeNull();
    expect(productInputError({ ...ok, name: '  ' })).toContain('nom');
    expect(productInputError({ ...ok, categoryId: 0 })).toContain('catégorie');
    expect(productInputError({ ...ok, price: 0 })).toContain('prix');
    expect(productInputError({ ...ok, stock: 1.5 })).toContain('stock');
  });

  it('garde les champs non affiches en modifiant un produit', () => {
    const product = { id: 7, name: 'Fauteuil', widthCm: 62, foldedWidthCm: 30, needs: ['WHEELCHAIR'], obstacles: [] } as unknown as Product;
    const input = toProductInput(product);
    expect(input).toMatchObject({ name: 'Fauteuil', widthCm: 62, foldedWidthCm: 30, needs: ['WHEELCHAIR'] });
    expect(input.needs).not.toBe(product.needs);
  });

  it('lit un nombre facultatif', () => {
    expect(optionalNumber('')).toBeNull();
    expect(optionalNumber('12,5')).toBe(12.5);
    expect(optionalNumber('abc')).toBeNull();
  });
});

describe('StoreApiService : administration', () => {
  let api: StoreApiService;
  let http: HttpTestingController;
  const base = `${DEFAULT_APP_CONFIG.apiBaseUrl}/api/v1/store`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG }],
    });
    api = TestBed.inject(StoreApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('ajuste le stock et fait avancer une commande', () => {
    api.adjustStock(4, -2).subscribe();
    const stock = http.expectOne(`${base}/products/4/stock`);
    expect(stock.request.method).toBe('PATCH');
    expect(stock.request.body).toEqual({ delta: -2 });
    stock.flush({});
    api.advanceOrder(9, 'SHIPPED').subscribe();
    const order = http.expectOne(`${base}/orders/9/status`);
    expect(order.request.method).toBe('PATCH');
    expect(order.request.body).toEqual({ status: 'SHIPPED' });
    order.flush({});
  });

  it('liste toutes les commandes sans filtre', () => {
    api.allOrders().subscribe();
    const req = http.expectOne(`${base}/orders`);
    expect(req.request.params.keys()).toEqual([]);
    req.flush([]);
  });

  it('cree, modifie et supprime produits et categories', () => {
    const input = { ...emptyProduct(1), name: 'Canne', price: 20 };
    api.createProduct(input).subscribe();
    expect(http.expectOne(`${base}/products`).request.method).toBe('POST');
    api.updateProduct(3, input).subscribe();
    expect(http.expectOne(`${base}/products/3`).request.method).toBe('PUT');
    api.deleteProduct(3).subscribe();
    expect(http.expectOne(`${base}/products/3`).request.method).toBe('DELETE');
    api.createCategory({ name: 'Cuisine', description: null }).subscribe();
    expect(http.expectOne(`${base}/categories`).request.body).toEqual({ name: 'Cuisine', description: null });
    api.deleteCategory(5).subscribe();
    expect(http.expectOne(`${base}/categories/5`).request.method).toBe('DELETE');
  });
});
