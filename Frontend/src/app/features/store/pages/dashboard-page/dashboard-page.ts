import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { AdminStats } from '../../data-access/admin-stats.models';
import { STATUS_LABELS } from '../../data-access/admin-stats.status';
import { StoreApiService } from '../../data-access/store-api.service';
import { formatPrice, storeErrorMessage } from '../../data-access/store-labels';



/** Tableau de bord de la boutique, réservé à l'administrateur. */
@Component({
  selector: 'wn-dashboard-page',
  imports: [RouterLink, PageHeader, Notice, Icon],  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './dashboard-page.html',
  styleUrl: './dashboard-page.scss',
})
export class DashboardPage {
  private readonly api = inject(StoreApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly stats = signal<AdminStats | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly maxCategoryRevenue = computed(() =>
    Math.max(1, ...(this.stats()?.salesByCategory.map((c) => c.revenue) ?? [])),
  );

  /** Chiffre d'affaires divisé par le nombre de commandes payées. */
  protected readonly averageBasket = computed(() => {
    const s = this.stats();
    return s && s.paidOrders ? s.revenue / s.paidOrders : 0;
  });

  protected readonly formatPrice = formatPrice;
  protected readonly statusLabels = STATUS_LABELS;

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .adminStats()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (stats) => {
          this.stats.set(stats);
          this.loading.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.loading.set(false);
          this.error.set(storeErrorMessage(err, 'Impossible de charger les statistiques.'));
        },
      });
  }
}
