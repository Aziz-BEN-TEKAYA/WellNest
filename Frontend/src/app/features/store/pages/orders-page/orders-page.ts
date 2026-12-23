import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { map } from 'rxjs';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { CartStore } from '../../data-access/cart.store';
import { StoreApiService } from '../../data-access/store-api.service';
import { ORDER_STATUS_LABELS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { Order, OrderStatus } from '../../data-access/store.models';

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

  /** Vrai si la commande a atteint (ou dépassé) cette étape de livraison. */
  protected reached(order: Order, step: OrderStatus): boolean {
    return this.progression.indexOf(order.status) >= this.progression.indexOf(step);
  }
}
