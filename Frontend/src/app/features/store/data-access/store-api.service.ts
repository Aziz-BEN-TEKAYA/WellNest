import { HttpClient, HttpParams, } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { APP_CONFIG } from '../../../core/config/app-config';
import {
  AutonomyNeed, Cart, CartItem, CategoryInput, CompatibleProducts, Tracking, KitResponse, Order, OrderStatus, Payment, PaymentMethod, Product,
  ProductFilters, ProductInput, StoreCategory,
} from './store.models';

import { AdminStats } from './admin-stats.models';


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

  // --- Commande (avec livraison integree) -> paiement ---
  createOrder(cartId: number, deliveryAddress: string): Observable<Order> {
    return this.http.post<Order>(`${this.baseUrl}/orders`, { cartId, deliveryAddress });
  }

  order(orderId: number): Observable<Order> {
    return this.http.get<Order>(`${this.baseUrl}/orders/${orderId}`);
  }

  ordersOfBuyer(buyerUserId: string): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.baseUrl}/orders`, { params: { buyerUserId } });
  }

  cancelOrder(orderId: number): Observable<Order> {
    return this.http.delete<Order>(`${this.baseUrl}/orders/${orderId}`);
  }

  paymentOf(orderId: number): Observable<Payment> {
    return this.http.get<Payment>(`${this.baseUrl}/orders/${orderId}/payment`);
  }

  track(trackingNumber: string): Observable<Tracking> {
    return this.http.get<Tracking>(`${this.baseUrl}/orders/track/${encodeURIComponent(trackingNumber)}`);
  }

  pay(orderId: number, method: PaymentMethod): Observable<Payment> {
    return this.http.post<Payment>(`${this.baseUrl}/orders/${orderId}/payment`, { method });
  }
  composeKit(needs: AutonomyNeed[], budget: number, userId: string): Observable<KitResponse> {
    const params = new HttpParams().set('needs', needs.join(',')).set('budget', budget).set('userId', userId);
    return this.http.get<KitResponse>(`${this.baseUrl}/kits`, { params });
  }



  adminStats(): Observable<AdminStats> {
    return this.http.get<AdminStats>(`${this.baseUrl}/admin/stats`);
  }

  /** Equipements qui supportent le poids de la personne (MS6 interroge Health Profile). */
  compatibleProducts(userId: string): Observable<CompatibleProducts> {
    return this.http.get<CompatibleProducts>(`${this.baseUrl}/products/compatible`, { params: { userId } });
  }

  // --- Administration du catalogue (role ADMIN, voir SecurityConfig de MS6) ---
  createProduct(input: ProductInput): Observable<Product> {
    return this.http.post<Product>(`${this.baseUrl}/products`, input);
  }

  updateProduct(id: number, input: ProductInput): Observable<Product> {
    return this.http.put<Product>(`${this.baseUrl}/products/${id}`, input);
  }

  /** delta > 0 : reception de marchandise ; delta < 0 : retrait (refuse si le stock ne suffit pas). */
  adjustStock(id: number, delta: number): Observable<Product> {
    return this.http.patch<Product>(`${this.baseUrl}/products/${id}/stock`, { delta });
  }

  deleteProduct(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/products/${id}`);
  }

  createCategory(input: CategoryInput): Observable<StoreCategory> {
    return this.http.post<StoreCategory>(`${this.baseUrl}/categories`, input);
  }

  updateCategory(id: number, input: CategoryInput): Observable<StoreCategory> {
    return this.http.put<StoreCategory>(`${this.baseUrl}/categories/${id}`, input);
  }

  deleteCategory(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/categories/${id}`);
  }

  // --- Livraisons (role ADMIN) ---
  /** Toutes les commandes (sans filtre acheteur ni beneficiaire). */
  allOrders(): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.baseUrl}/orders`);
  }

  /** Une etape de livraison : PREPARING, puis SHIPPED, puis DELIVERED. */
  advanceOrder(orderId: number, status: OrderStatus): Observable<Order> {
    return this.http.patch<Order>(`${this.baseUrl}/orders/${orderId}/status`, { status });
  }

}
