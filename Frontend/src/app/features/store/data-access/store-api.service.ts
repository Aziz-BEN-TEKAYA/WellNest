import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import { Cart, CartItem, Delivery, Order, Payment, PaymentMethod, Product, ProductFilters, StoreCategory } from './store.models';

/**
 * Acces HTTP au microservice Equipment Store (MS6, base /api/v1/store).
 * Une methode par endpoint, sans logique metier : l'etat du panier est gere par CartStore.
 */
@Injectable({ providedIn: 'root' })
export class StoreApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${inject(APP_CONFIG).apiBaseUrl}/api/v1/store`;

  // --- Catalogue ---
  categories(): Observable<StoreCategory[]> {
    return this.http.get<StoreCategory[]>(`${this.baseUrl}/categories`);
  }

  products(filters: ProductFilters = {}): Observable<Product[]> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== null && value !== undefined && value !== '') params = params.set(key, String(value));
    }
    return this.http.get<Product[]>(`${this.baseUrl}/products`, { params });
  }

  product(id: number): Observable<Product> {
    return this.http.get<Product>(`${this.baseUrl}/products/${id}`);
  }

  // --- Panier (un panier par utilisateur) ---
  cartOfUser(userId: string): Observable<Cart> {
    return this.http.get<Cart>(`${this.baseUrl}/carts`, { params: { userId } });
  }

  createCart(userId: string): Observable<Cart> {
    return this.http.post<Cart>(`${this.baseUrl}/carts`, { userId });
  }

  cart(cartId: number): Observable<Cart> {
    return this.http.get<Cart>(`${this.baseUrl}/carts/${cartId}`);
  }

  addItem(cartId: number, productId: number, quantity: number): Observable<CartItem> {
    return this.http.post<CartItem>(`${this.baseUrl}/carts/${cartId}/items`, { productId, quantity });
  }

  updateItem(cartId: number, itemId: number, quantity: number): Observable<CartItem> {
    return this.http.put<CartItem>(`${this.baseUrl}/carts/${cartId}/items/${itemId}`, { quantity });
  }

  removeItem(cartId: number, itemId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/carts/${cartId}/items/${itemId}`);
  }

  // --- Commande -> paiement -> livraison ---
  createOrder(cartId: number): Observable<Order> {
    return this.http.post<Order>(`${this.baseUrl}/orders`, { cartId });
  }

  ordersOfBuyer(buyerUserId: string): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.baseUrl}/orders`, { params: { buyerUserId } });
  }

  cancelOrder(orderId: number): Observable<Order> {
    return this.http.delete<Order>(`${this.baseUrl}/orders/${orderId}`);
  }

  pay(orderId: number, method: PaymentMethod): Observable<Payment> {
    return this.http.post<Payment>(`${this.baseUrl}/orders/${orderId}/payment`, { method });
  }

  createDelivery(orderId: number, address: string): Observable<Delivery> {
    return this.http.post<Delivery>(`${this.baseUrl}/orders/${orderId}/delivery`, { address });
  }

  delivery(orderId: number): Observable<Delivery> {
    return this.http.get<Delivery>(`${this.baseUrl}/orders/${orderId}/delivery`);
  }
}
