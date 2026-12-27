import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import { CartStore } from '../../data-access/cart.store';
import { StoreApiService } from '../../data-access/store-api.service';
import { NEED_LABELS, OBSTACLE_LABELS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { AutonomyNeed, CompatibleProducts, Obstacle, Product, StoreCategory } from '../../data-access/store.models';
import { AuthService } from '../../../../core/auth/auth.service';
import { CurrentUserService } from '../../../../core/services/current-user.service';

/** Catalogue : filtres simples (obstacle, categorie, besoin, mot-cle, en stock) et ajout direct au panier. */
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
  protected readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly user = inject(CurrentUserService);

  protected readonly categories = signal<StoreCategory[]>([]);
  protected readonly products = signal<Product[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly added = signal<string | null>(null);
  protected readonly showFilters = signal(false);

  protected readonly categoryId = signal<number | null>(null);
  protected readonly need = signal<AutonomyNeed | null>(null);
  protected readonly obstacle = signal<Obstacle | null>(null);
  protected readonly onlyAvailable = signal(true);
  protected keyword = '';

  /** Filtre « adapté à mon poids » : liste fournie par MS6, qui lit le poids dans le dossier santé. */
  protected readonly onlyCompatible = signal(false);
  protected readonly compatible = signal<CompatibleProducts | null>(null);
  protected readonly compatibleLoading = signal(false);
  private readonly compatibleIds = computed(() => new Set(this.compatible()?.products.map((p) => p.id) ?? []));
  protected readonly visibleProducts = computed(() => {
    const compat = this.compatible();
    if (!this.onlyCompatible() || !compat?.weightChecked) return this.products();
    const ids = this.compatibleIds();
    return this.products().filter((p) => ids.has(p.id));
  });
  protected readonly hiddenByWeight = computed(() => this.products().length - this.visibleProducts().length);

  protected readonly needs = Object.entries(NEED_LABELS) as [AutonomyNeed, string][];
  protected readonly needIcons: Record<string, string> = {
    'Marcher': '🚶',
    'Fauteuil roulant': '♿',
    'Équilibre, éviter les chutes': '⚖️',
    'Saisir les objets': '✋',
    'Mieux voir': '👁️',
    'Mieux entendre': '👂',
  };
  protected readonly places = Object.entries(OBSTACLE_LABELS) as [Obstacle, string][];
  protected readonly placeIcons: Record<Obstacle, string> = {
    STAIRS: '🪜',
    BATHROOM_TOILET: '🚿',
    NARROW_DOOR: '🚪',
    SLIPPERY_FLOOR: '💧',
    SIT_STAND: '🪑',
    REACHING_OBJECTS: '🤲',
  };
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

  protected chooseNeed(need: AutonomyNeed): void {
    this.obstacle.set(null);
    this.need.set(this.need() === need ? null : need);
    this.search();
  }

  /** Un clic sur un obstacle repart de zero, pour eviter les filtres caches qui se cumulent. */
  protected chooseObstacle(obstacle: Obstacle): void {
    this.obstacle.set(this.obstacle() === obstacle ? null : obstacle);
    this.need.set(null);
    this.categoryId.set(null);
    this.keyword = '';
    this.search();
  }

  protected toggleAvailable(): void {
    this.onlyAvailable.update((v) => !v);
    this.search();
  }

  protected toggleCompatible(): void {
    const on = !this.onlyCompatible();
    this.onlyCompatible.set(on);
    if (!on || this.compatible()) return;
    this.compatibleLoading.set(true);
    this.api.compatibleProducts(this.user.userId()).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (c) => {
        this.compatible.set(c);
        this.compatibleLoading.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.compatibleLoading.set(false);
        this.onlyCompatible.set(false);
        this.error.set(storeErrorMessage(err, 'Impossible de vérifier les équipements adaptés à votre poids.'));
      },
    });
  }

  protected formatWeight(kg: number): string {
    return `${kg.toLocaleString('fr-FR', { maximumFractionDigits: 1 })} kg`;
  }

  protected toggleFilters(): void {
    this.showFilters.update((v) => !v);
  }

  protected closeMessages(): void {
    this.added.set(null);
    this.error.set(null);
  }

  protected search(): void {
    this.loading.set(true);
    this.api
      .products({
        categoryId: this.categoryId(),
        need: this.need(),
        obstacle: this.obstacle(),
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
    this.closeMessages();
    this.cartStore.add(product.id).subscribe({
      next: () => this.added.set(product.name),
      error: (err: HttpErrorResponse) => this.error.set(storeErrorMessage(err, "L'équipement n'a pas pu être ajouté.")),
    });
  }
}
