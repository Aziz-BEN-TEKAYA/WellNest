import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../core/config/app-config';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { CartStore } from './cart.store';
import { Cart } from './store.models';

const USER = 'u-1';
const cart: Cart = { id: 7, userId: USER, items: [], totalAmount: 0 } as unknown as Cart;

describe('Panier : un seul panier par utilisateur', () => {
  let store: CartStore;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: CurrentUserService, useValue: { userId: () => USER } },
      ],
    });
    store = TestBed.inject(CartStore);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  const isCartsOfUser = (r: { method: string; url: string }) => r.method === 'GET' && r.url.endsWith('/carts');
  const isCreate = (r: { method: string; url: string }) => r.method === 'POST' && r.url.endsWith('/carts');

  it('deux ajouts simultanes ne creent le panier qu une fois', () => {
    store.add(1).subscribe();
    store.add(2).subscribe();

    http.expectOne(isCartsOfUser).flush('absent', { status: 404, statusText: 'Not Found' });
    http.expectOne(isCreate).flush(cart);
    http.match((r) => r.method === 'POST' && r.url.endsWith('/carts/7/items')).forEach((r) => r.flush({}));
    http.match((r) => r.method === 'GET' && r.url.endsWith('/carts/7')).forEach((r) => r.flush(cart));

    expect(store.cart()?.id).toBe(7);
  });

  it('reprend le panier existant si la creation repond 409', () => {
    store.add(1).subscribe();

    http.expectOne(isCartsOfUser).flush('absent', { status: 404, statusText: 'Not Found' });
    http.expectOne(isCreate).flush('deja un panier', { status: 409, statusText: 'Conflict' });
    http.expectOne(isCartsOfUser).flush(cart);
    http.expectOne((r) => r.url.endsWith('/carts/7/items')).flush({});
    http.expectOne((r) => r.method === 'GET' && r.url.endsWith('/carts/7')).flush(cart);

    expect(store.cart()?.id).toBe(7);
  });
});
