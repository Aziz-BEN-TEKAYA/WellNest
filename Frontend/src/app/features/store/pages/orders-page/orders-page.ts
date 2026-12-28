import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { map } from 'rxjs';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { CartStore } from '../../data-access/cart.store';
import { StoreApiService } from '../../data-access/store-api.service';
import { ORDER_STATUS_LABELS, PAYMENT_METHODS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { Order, OrderStatus, Payment, Tracking } from '../../data-access/store.models';

/** Mes commandes : statut de chaque commande et suivi de la livraison (intégrée à la commande). */
@Component({
  selector: 'wn-orders-page',
  imports: [DatePipe, RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './orders-page.html',
  styleUrl: './orders-page.scss',
})
export class OrdersPage {
  private readonly api = inject(StoreApiService);
  private readonly cartStore = inject(CartStore);
  private readonly destroyRef = inject(DestroyRef);
  /** Numero de suivi venu du bouton « Suivre ma commande » du panier (?suivi=WN-...) : suivi affiche d'emblee. */
  protected readonly requestedTracking = inject(ActivatedRoute).snapshot.queryParamMap.get('suivi') ?? '';

  protected readonly orders = signal<Order[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly orderLabels = ORDER_STATUS_LABELS;
  protected readonly formatPrice = formatPrice;

  /** Les 3 étapes du suivi de livraison, qui sont aussi des statuts de la commande. */
  protected readonly steps: OrderStatus[] = ['PREPARING', 'SHIPPED', 'DELIVERED'];

  /** Ordre d'avancement d'une commande payée (annulée ou refusée : aucune étape atteinte). */
  private readonly progression: OrderStatus[] = ['PENDING', 'PAID', 'PREPARING', 'SHIPPED', 'DELIVERED'];

  constructor() {
    if (this.requestedTracking) this.trackNumber(this.requestedTracking);
    this.api
      .ordersOfBuyer(this.cartStore.userId)
      .pipe(
        map((orders) => [...orders].sort((a, b) => b.orderDate.localeCompare(a.orderDate))),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (orders) => {
          this.orders.set(orders);
          this.loading.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.loading.set(false);
          this.error.set(storeErrorMessage(err, 'Impossible de charger vos commandes.'));
        },
      });
  }

  // ---------- Suivre un colis par son numero (GET /orders/track/{numero})
  protected readonly tracking = signal<Tracking | null>(null);
  protected readonly trackError = signal<string | null>(null);

  protected track(input: HTMLInputElement): void {
    this.trackNumber(input.value);
  }

  private trackNumber(value: string): void {
    const no = value.trim();
    this.tracking.set(null);
    if (!no) {
      this.trackError.set('Indiquez le numéro de suivi, par exemple celui reçu après votre commande.');
      return;
    }
    this.trackError.set(null);
    this.api.track(no).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (t) => this.tracking.set(t),
      error: (err: HttpErrorResponse) =>
        this.trackError.set(err.status === 404 ? 'Aucun colis ne correspond à ce numéro.' : storeErrorMessage(err, 'Le suivi ne répond pas.')),
    });
  }

  // ---------- Paiement d'une commande (GET /orders/{id}/payment)
  protected readonly payments = signal<Record<number, Payment | 'none'>>({});
  private readonly methodLabels = Object.fromEntries(PAYMENT_METHODS.map((m) => [m.value, m.label])) as Record<string, string>;

  protected showPayment(order: Order): void {
    if (this.payments()[order.id]) {
      const { [order.id]: _, ...rest } = this.payments();
      this.payments.set(rest);
      return;
    }
    this.api.paymentOf(order.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (p) => this.payments.update((all) => ({ ...all, [order.id]: p })),
      error: () => this.payments.update((all) => ({ ...all, [order.id]: 'none' })),
    });
  }

  protected methodLabel(p: Payment): string {
    return this.methodLabels[p.method] ?? p.method;
  }

  protected paymentStatus(p: Payment): string {
    return { PENDING: 'En attente', COMPLETED: 'Payé', FAILED: 'Échoué' }[p.status] ?? p.status;
  }

  /** Vrai si la commande a atteint (ou dépassé) cette étape de livraison. */
  protected reached(order: Order, step: OrderStatus): boolean {
    return this.progression.indexOf(order.status) >= this.progression.indexOf(step);
  }
}
