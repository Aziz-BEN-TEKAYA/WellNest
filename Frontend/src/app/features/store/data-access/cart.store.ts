import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, map, of, shareReplay, switchMap, tap, throwError } from 'rxjs';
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
  /** Recuperation/creation du panier en cours : partagee par les ajouts simultanes (sinon deux POST et un 409). */
  private pending: Observable<Cart> | null = null;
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
   * Passe commande dans l'ordre impose par MS6 :
   * commande avec l'adresse (PENDING) -> paiement (PAID, MS6 cree alors le numero de suivi)
   * -> relecture de la commande pour obtenir ce numero.
   * MS6 vide le panier a la creation de la commande.
   */
  checkout(method: PaymentMethod, address: string): Observable<{ order: Order; trackingNumber: string }> {
    const cart = this.requireCart();
    return this.api.createOrder(cart.id, address).pipe(
      switchMap((order) => this.api.pay(order.id, method).pipe(switchMap(() => this.api.order(order.id)))),
      map((order) => ({ order, trackingNumber: order.delivery?.trackingNumber ?? '' })),
      tap(() => this.refresh(cart.id).subscribe()),
    );
  }

  private ensureCart(): Observable<Cart> {
    const current = this.state();
    if (current) return of(current);
    this.pending ??= this.api.cartOfUser(this.userId).pipe(
      catchError((err: HttpErrorResponse) =>
        err.status === 404 ? this.createOrReuse() : throwError(() => err),
      ),
      tap((cart) => this.state.set(cart)),
      finalize(() => (this.pending = null)),
      shareReplay(1),
    );
    return this.pending;
  }

  /** Cree le panier ; s'il vient d'etre cree ailleurs (autre onglet : 409), on relit celui qui existe. */
  private createOrReuse(): Observable<Cart> {
    return this.api.createCart(this.userId).pipe(
      catchError((err: HttpErrorResponse) =>
        err.status === 409 ? this.api.cartOfUser(this.userId) : throwError(() => err),
      ),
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
