import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { CartStore } from '../../data-access/cart.store';
import { StoreApiService } from '../../data-access/store-api.service';
import { NEED_LABELS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { AutonomyNeed, Product, StoreCategory } from '../../data-access/store.models';
import { AuthService } from '../../../../core/auth/auth.service';

/** Catalogue : filtres simples (categorie, besoin, mot-cle, en stock) et ajout direct au panier. */
@Component({
  selector: 'wn-catalog-page',
  imports: [FormsModule, RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './catalog-page.html',
  styleUrl: './catalog-page.scss',
})
export class CatalogPage {
  private readonly api = inject(StoreApiService);
  protected readonly cartStore = inject(CartStore);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly categories = signal<StoreCategory[]>([]);
  protected readonly products = signal<Product[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly added = signal<string | null>(null);

  protected readonly categoryId = signal<number | null>(null);
  protected readonly need = signal<AutonomyNeed | null>(null);
  protected readonly onlyAvailable = signal(true);
  protected keyword = '';

  protected readonly needs = Object.entries(NEED_LABELS) as [AutonomyNeed, string][];
  protected readonly formatPrice = formatPrice;

  constructor() {
    this.api.categories().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (c) => this.categories.set(c),
      error: (err: HttpErrorResponse) => this.error.set(storeErrorMessage(err, 'Impossible de charger les catégories.')),
    });
    this.cartStore.load().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({ error: () => undefined });
    this.search();
  }

  protected chooseCategory(id: number | null): void {
    this.categoryId.set(id);
    this.search();
  }

  protected chooseNeed(need: AutonomyNeed | null): void {
    this.need.set(this.need() === need ? null : need);
    this.search();
  }

  protected toggleAvailable(): void {
    this.onlyAvailable.update((v) => !v);
    this.search();
  }

  protected search(): void {
    this.loading.set(true);
    this.api
      .products({
        categoryId: this.categoryId(),
        need: this.need(),
        available: this.onlyAvailable() ? true : null,
        keyword: this.keyword.trim() || null,
        sort: 'PRICE_ASC',
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (p) => {
          this.products.set(p);
          this.error.set(null);
          this.loading.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.error.set(storeErrorMessage(err, 'Impossible de charger les équipements.'));
          this.loading.set(false);
        },
      });
  }

  protected addToCart(product: Product): void {
    this.cartStore.add(product.id).subscribe({
      next: () => this.added.set(product.name),
      error: (err: HttpErrorResponse) => this.error.set(storeErrorMessage(err, "L'équipement n'a pas pu être ajouté.")),
    });
  }

  protected readonly auth = inject(AuthService);
}
