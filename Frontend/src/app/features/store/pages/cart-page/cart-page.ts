import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { CartStore } from '../../data-access/cart.store';
import { PAYMENT_METHODS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { CartItem, PaymentMethod } from '../../data-access/store.models';

/** Panier : quantites, total, puis commande en une seule etape (adresse + mode de paiement). */
@Component({
  selector: 'wn-cart-page',
  imports: [ReactiveFormsModule, RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './cart-page.html',
  styleUrl: './cart-page.scss',
})
export class CartPage {
  protected readonly cartStore = inject(CartStore);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly confirmation = signal<{ orderId: number; trackingNumber: string; total: number } | null>(null);

  protected readonly methods = PAYMENT_METHODS;
  protected readonly formatPrice = formatPrice;

  protected readonly form = this.fb.group({
    address: ['', [Validators.required, Validators.maxLength(300)]],
    method: ['CASH_ON_DELIVERY' as PaymentMethod],
  });

  constructor() {
    this.cartStore
      .load()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => this.loading.set(false),
        error: (err: HttpErrorResponse) => {
          this.loading.set(false);
          this.error.set(storeErrorMessage(err, 'Impossible de charger le panier.'));
        },
      });
  }

  protected changeQuantity(item: CartItem, delta: number): void {
    const quantity = item.quantity + delta;
    this.run(quantity < 1 ? this.cartStore.remove(item.id) : this.cartStore.setQuantity(item.id, quantity), "La quantité n'a pas pu être modifiée.");
  }

  protected remove(item: CartItem): void {
    this.run(this.cartStore.remove(item.id), "L'article n'a pas pu être retiré.");
  }

  protected chooseMethod(method: PaymentMethod): void {
    this.form.controls.method.setValue(method);
  }

  protected order(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const { address, method } = this.form.getRawValue();
    const total = this.cartStore.total();
    this.busy.set(true);
    this.error.set(null);
    this.cartStore.checkout(method, address.trim()).subscribe({
      next: ({ order, trackingNumber }) => {
        this.busy.set(false);
        this.confirmation.set({ orderId: order.id, trackingNumber, total });
      },
      error: (err: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(storeErrorMessage(err, "La commande n'a pas pu être passée."));
      },
    });
  }

  private run(action: ReturnType<CartStore['remove']>, fallback: string): void {
    this.busy.set(true);
    action.subscribe({
      next: () => this.busy.set(false),
      error: (err: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(storeErrorMessage(err, fallback));
      },
    });
  }
}
