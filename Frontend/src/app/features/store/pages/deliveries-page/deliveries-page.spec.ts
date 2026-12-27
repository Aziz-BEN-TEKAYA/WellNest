import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../../core/config/app-config';
import { DeliveriesPage } from './deliveries-page';

const BASE = `${DEFAULT_APP_CONFIG.apiBaseUrl}/api/v1/store`;
const order = (id: number, status: string) => ({
  id, status, buyerUserId: 'fatima', beneficiaryUserId: 'fatima', orderDate: `2026-12-2${id}T10:00:00`, totalAmount: 50,
  items: [{ id: id * 10, productId: 1, productName: 'Canne simple', quantity: 1, unitPrice: 50, subtotal: 50 }],
  delivery: { address: '12 rue des Oliviers', trackingNumber: `WN-${id}`, estimatedDeliveryDate: '2026-12-30' },
});

describe('DeliveriesPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<DeliveriesPage>;
  const el = () => fixture.nativeElement as HTMLElement;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [DeliveriesPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(), { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DeliveriesPage);
    http.expectOne(`${BASE}/orders`).flush([order(1, 'DELIVERED'), order(2, 'PAID'), order(3, 'PREPARING'), order(4, 'PENDING')]);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('montre d abord les commandes a traiter', () => {
    const titles = [...el().querySelectorAll('h2')].map((h) => h.textContent?.trim());
    expect(titles).toEqual(['Commande n° 2', 'Commande n° 3']);
    expect(el().textContent).toContain('À traiter (2)');
  });

  it('fait avancer une commande d une etape', () => {
    const button = [...el().querySelectorAll('button')].find((b) => b.textContent?.includes('Commencer la préparation'))!;
    button.click();
    const req = http.expectOne(`${BASE}/orders/2/status`);
    expect(req.request.body).toEqual({ status: 'PREPARING' });
    req.flush(order(2, 'PREPARING'));
    fixture.detectChanges();
    expect(el().textContent).toContain('Commande n° 2 :');
    expect([...el().querySelectorAll('button')].filter((b) => b.textContent?.includes('Marquer comme expédiée')).length).toBe(2);
  });
});
