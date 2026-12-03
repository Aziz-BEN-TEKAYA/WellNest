import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of, switchMap } from 'rxjs';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { CartStore } from '../../data-access/cart.store';
import { StoreApiService } from '../../data-access/store-api.service';
import { DELIVERY_STATUS_LABELS, ORDER_STATUS_LABELS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { Delivery, Order } from '../../data-access/store.models';

interface OrderView {
  order: Order;
  delivery: Delivery | null;
}

/** Mes commandes : statut de chaque commande et suivi de la livraison. */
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

  protected readonly orders = signal<OrderView[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly orderLabels = ORDER_STATUS_LABELS;
  protected readonly deliveryLabels = DELIVERY_STATUS_LABELS;
  protected readonly formatPrice = formatPrice;
  protected readonly steps = ['PREPARING', 'IN_TRANSIT', 'DELIVERED'] as const;

  constructor() {
    this.api
      .ordersOfBuyer(this.cartStore.userId)
      .pipe(
        map((orders) => [...orders].sort((a, b) => b.orderDate.localeCompare(a.orderDate))),
        // La livraison n'existe que pour une commande payee : absence = null, sans erreur.
        switchMap((orders) =>
          orders.length
            ? forkJoin(orders.map((order) => this.api.delivery(order.id).pipe(map((d) => ({ order, delivery: d })), catchError(() => of({ order, delivery: null })))))
            : of([]),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (views) => {
          this.orders.set(views);
          this.loading.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.loading.set(false);
          this.error.set(storeErrorMessage(err, 'Impossible de charger vos commandes.'));
        },
      });
  }

  protected reached(delivery: Delivery, step: (typeof this.steps)[number]): boolean {
    return this.steps.indexOf(step) <= this.steps.indexOf(delivery.status);
  }
}
