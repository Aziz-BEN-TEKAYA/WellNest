import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { DELIVERY_ORDER, nextDeliveryStep } from '../../data-access/store-admin';
import { StoreApiService } from '../../data-access/store-api.service';
import { ORDER_STATUS_LABELS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { Order, OrderStatus } from '../../data-access/store.models';

type Filter = 'TODO' | 'ALL' | OrderStatus;

/** Suivi des livraisons par l'administrateur : faire avancer chaque commande payee (MS6). */
@Component({
  selector: 'wn-deliveries-page',
  imports: [RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './deliveries-page.html',
  styleUrl: './deliveries-page.scss',
})
export class DeliveriesPage {
  private readonly api = inject(StoreApiService);

  protected readonly orders = signal<Order[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly busyId = signal<number | null>(null);
  protected readonly filter = signal<Filter>('TODO');

  protected readonly filters: { value: Filter; label: string }[] = [
    { value: 'TODO', label: 'À traiter' },
    { value: 'SHIPPED', label: 'En route' },
    { value: 'DELIVERED', label: 'Livrées' },
    { value: 'ALL', label: 'Toutes' },
  ];

  protected readonly todoCount = computed(() => this.orders().filter((o) => o.status === 'PAID' || o.status === 'PREPARING').length);

  protected readonly visible = computed(() => {
    const f = this.filter();
    return this.orders()
      .filter((o) => f === 'ALL' || (f === 'TODO' ? o.status === 'PAID' || o.status === 'PREPARING' : o.status === f))
      .sort((a, b) => DELIVERY_ORDER[a.status] - DELIVERY_ORDER[b.status] || a.orderDate.localeCompare(b.orderDate));
  });

  protected readonly statusLabels = ORDER_STATUS_LABELS;
  protected readonly formatPrice = formatPrice;
  protected readonly nextStep = nextDeliveryStep;

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.api.allOrders().subscribe({
      next: (orders) => {
        this.orders.set(orders);
        this.loading.set(false);
        this.error.set(null);
      },
      error: (err: HttpErrorResponse) => {
        this.loading.set(false);
        this.error.set(storeErrorMessage(err, 'Impossible de charger les commandes.'));
      },
    });
  }

  protected advance(order: Order): void {
    const step = nextDeliveryStep(order.status);
    if (!step) return;
    this.busyId.set(order.id);
    this.api.advanceOrder(order.id, step.status).subscribe({
      next: (updated) => {
        this.busyId.set(null);
        this.orders.update((all) => all.map((o) => (o.id === updated.id ? updated : o)));
        this.message.set(`Commande n° ${order.id} : ${ORDER_STATUS_LABELS[updated.status].toLowerCase()}.`);
      },
      error: (err: HttpErrorResponse) => {
        this.busyId.set(null);
        this.message.set(storeErrorMessage(err, 'La commande n’a pas pu avancer.'));
      },
    });
  }

  protected date(value: string | null | undefined): string {
    return value ? new Date(value).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' }) : '—';
  }
}
