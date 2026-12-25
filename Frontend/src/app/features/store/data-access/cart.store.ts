import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, map, of, switchMap, tap, throwError } from 'rxjs';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { StoreApiService } from './store-api.service';
import { Cart, Order, PaymentMethod } from './store.models';

/**
 * Etat du panier de l'utilisateur courant (patron Facade + etat en signaux).
 * Les pages lisent cart() / itemCount() et appellent add(), setQuantity(), remove(), checkout().
 * MS6 n'autorise qu'un panier par utilisateur : on le recupere, ou on le cree s'il n'existe pas.
 */
@Injectable({ providedIn: 'root' })
export class CartStore {
  private readonly api = inject(StoreApiService);
  private readonly user = inject(CurrentUserService);

  private readonly state = signal<Cart | null>(null);
  readonly cart = this.state.asReadonly();
  readonly itemCount = computed(() => this.state()?.items.reduce((sum, item) => sum + item.quantity, 0) ?? 0);
  readonly total = computed(() => this.state()?.totalAmount ?? 0);

  /** Identifiant utilisateur au format de MS6 (texte). */
  get userId(): string {
    return this.user.userId();
  }

  /** Charge le panier (sans le creer). Absent = panier vide. */
  load(): Observable<Cart | null> {
    return this.api.cartOfUser(this.userId).pipe(
      tap((cart) => this.state.set(cart)),
      catchError((err: HttpErrorResponse) => (err.status === 404 ? of(null) : throwError(() => err))),
    );
  }

  add(productId: number, quantity = 1): Observable<Cart> {
    return this.ensureCart().pipe(
      switchMap((cart) => this.api.addItem(cart.id, productId, quantity).pipe(map(() => cart.id))),
      switchMap((cartId) => this.refresh(cartId)),
    );
  }

  setQuantity(itemId: number, quantity: number): Observable<Cart> {
    const cart = this.requireCart();
    return this.api.updateItem(cart.id, itemId, quantity).pipe(switchMap(() => this.refresh(cart.id)));
  }

  remove(itemId: number): Observable<Cart> {
    const cart = this.requireCart();
    return this.api.removeItem(cart.id, itemId).pipe(switchMap(() => this.refresh(cart.id)));
  }

  /**
   * Passe commande en 2 appels, dans l'ordre impose par MS6 :
   * commande avec l'adresse (PENDING, numero de suivi inclus) -> paiement (PAID).
   * MS6 vide le panier a la creation de la commande.
   */
  checkout(method: PaymentMethod, address: string): Observable<{ order: Order; trackingNumber: string }> {
    const cart = this.requireCart();
    return this.api.createOrder(cart.id, address).pipe(
      switchMap((created) =>
        this.api.pay(created.id, method).pipe(
          // Le numéro de suivi est créé au paiement : on relit la commande une fois payée.
          switchMap(() => this.api.order(created.id)),
        ),
      ),
      map((order) => ({ order, trackingNumber: order.delivery?.trackingNumber ?? '' })),
      tap(() => this.refresh(cart.id).subscribe()),
    );
  }

  private ensureCart(): Observable<Cart> {
    const current = this.state();
    if (current) return of(current);
    return this.api.cartOfUser(this.userId).pipe(
      catchError((err: HttpErrorResponse) =>
        err.status === 404 ? this.api.createCart(this.userId) : throwError(() => err),
      ),
      tap((cart) => this.state.set(cart)),
    );
  }

  private refresh(cartId: number): Observable<Cart> {
    return this.api.cart(cartId).pipe(tap((cart) => this.state.set(cart)));
  }

  private requireCart(): Cart {
    const cart = this.state();
    if (!cart) throw new Error('Panier non charge');
    return cart;
  }
}
