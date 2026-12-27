import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { concatMap, finalize, from, toArray } from 'rxjs';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { CartStore } from '../../data-access/cart.store';
import { StoreApiService } from '../../data-access/store-api.service';
import { NEED_LABELS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { AutonomyNeed, Kit, KitItem, KitResponse } from '../../data-access/store.models';

/** Composer un kit selon le besoin et le budget : trois gammes de prix (aide au choix commerciale). */
@Component({
  selector: 'wn-kit-page',
  imports: [FormsModule, RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './kit-page.html',
  styleUrl: './kit-page.scss',
})
export class KitPage {
  private readonly api = inject(StoreApiService);
  private readonly cartStore = inject(CartStore);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly maxNeeds = 3;
  protected readonly budgets = [100, 200, 400];
  protected readonly needOptions = Object.entries(NEED_LABELS) as [AutonomyNeed, string][];
  protected readonly needIcons: Record<AutonomyNeed, string> = {
    WALKING_AID: '🚶',
    WHEELCHAIR: '♿',
    BALANCE_FALL_PREVENTION: '⚖️',
    GRIP_DEXTERITY: '✋',
    VISION: '👁️',
    HEARING: '👂',
  };
  protected readonly selected = signal<AutonomyNeed[]>([]);
  protected budget = 200;

  protected readonly result = signal<KitResponse | null>(null);
  protected readonly loading = signal(false);
  protected readonly adding = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly added = signal<Kit | null>(null);

  protected readonly formatPrice = formatPrice;

  protected isSelected(need: AutonomyNeed): boolean {
    return this.selected().includes(need);
  }

  protected toggle(need: AutonomyNeed): void {
    const current = this.selected();
    if (current.includes(need)) {
      this.selected.set(current.filter((n) => n !== need));
    } else if (current.length < this.maxNeeds) {
      this.selected.set([...current, need]);
    }
    this.reset();
  }

  protected chooseBudget(amount: number): void {
    this.budget = amount;
    this.reset();
  }

  /** Un choix a changé : les anciens kits ne sont plus valables. */
  protected reset(): void {
    this.result.set(null);
    this.error.set(null);
    this.added.set(null);
  }

  protected coveredLabels(item: KitItem): string {
    return item.coveredNeeds.map((need) => NEED_LABELS[need]).join(', ');
  }

  protected search(): void {
    this.reset();
    if (!this.selected().length) {
      this.error.set('Choisissez au moins un besoin.');
      return;
    }
    if (!(this.budget > 0)) {
      this.error.set('Indiquez un budget supérieur à 0.');
      return;
    }
    this.loading.set(true);
    this.api
      .composeKit(this.selected(), this.budget, this.cartStore.userId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          this.result.set(response);
          this.loading.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.loading.set(false);
          this.error.set(storeErrorMessage(err, 'Impossible de composer un kit.'));
        },
      });
  }

  /** Ajoute les produits du kit un par un (le panier est créé à la première ligne). */
  protected addKit(kit: Kit): void {
    this.error.set(null);
    this.added.set(null);
    this.adding.set(true);
    from(kit.items)
      .pipe(
        concatMap((item) => this.cartStore.add(item.productId, 1)),
        toArray(),
        finalize(() => this.adding.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => this.added.set(kit),
        error: (err: HttpErrorResponse) =>
          this.error.set(storeErrorMessage(err, "Impossible d'ajouter le kit au panier.")),
      });
  }
}
