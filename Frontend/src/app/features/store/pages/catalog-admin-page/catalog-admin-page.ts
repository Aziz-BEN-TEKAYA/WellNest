import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, Injector, afterNextRender, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, forkJoin } from 'rxjs';
import { Icon, Notice, PageHeader } from '../../../../shared/ui';
import {
  emptyProduct,
  optionalNumber,
  productInputError,
  toProductInput,
} from '../../data-access/store-admin';
import { StoreApiService } from '../../data-access/store-api.service';
import { NEED_LABELS, OBSTACLE_LABELS, USAGE_LABELS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { AutonomyNeed, Obstacle, Product, ProductInput, StoreCategory, UsageDuration } from '../../data-access/store.models';

/** Gestion du catalogue par l'administrateur : produits, stock et categories (MS6). */
@Component({
  selector: 'wn-catalog-admin-page',
  imports: [RouterLink, PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './catalog-admin-page.html',
  styleUrl: './catalog-admin-page.scss',
})
export class CatalogAdminPage {
  private readonly api = inject(StoreApiService);
  private readonly injector = inject(Injector);

  protected readonly products = signal<Product[]>([]);
  protected readonly categories = signal<StoreCategory[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly keyword = signal('');
  protected readonly categoryFilter = signal<number | null>(null);
  protected readonly visibleProducts = computed(() => {
    const words = this.keyword().trim().toLowerCase();
    const cat = this.categoryFilter();
    return this.products()
      .filter((p) => (cat === null || p.categoryId === cat) && (!words || p.name.toLowerCase().includes(words)))
      .sort((a, b) => a.stock - b.stock || a.name.localeCompare(b.name));
  });
  protected readonly productsByCategory = computed(() => {
    const counts = new Map<number, number>();
    for (const p of this.products()) counts.set(p.categoryId, (counts.get(p.categoryId) ?? 0) + 1);
    return counts;
  });

  protected readonly formatPrice = formatPrice;
  protected readonly needs = Object.entries(NEED_LABELS) as [AutonomyNeed, string][];
  protected readonly obstacles = Object.entries(OBSTACLE_LABELS) as [Obstacle, string][];
  protected readonly usages = Object.entries(USAGE_LABELS) as [UsageDuration, string][];

  // ---------- Formulaire produit (creation ou modification) ----------
  /** null : formulaire ferme ; 0 : nouveau produit ; sinon id du produit modifie. */
  protected readonly editingId = signal<number | null>(null);
  protected readonly draft = signal<ProductInput>(emptyProduct(null));
  protected readonly formError = signal<string | null>(null);

  // ---------- Stock et categories ----------
  protected readonly stockDelta = signal<Record<number, string>>({});
  protected readonly newCategory = signal('');
  protected readonly renamingId = signal<number | null>(null);
  protected readonly renameValue = signal('');

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    forkJoin({ products: this.api.products(), categories: this.api.categories() }).subscribe({
      next: ({ products, categories }) => {
        this.products.set(products);
        this.categories.set([...categories].sort((a, b) => a.name.localeCompare(b.name)));
        this.loading.set(false);
        this.error.set(null);
      },
      error: (err: HttpErrorResponse) => {
        this.loading.set(false);
        this.error.set(storeErrorMessage(err, 'Impossible de charger le catalogue.'));
      },
    });
  }

  // ---------- Produits ----------
  protected newProduct(): void {
    this.draft.set(emptyProduct(this.categoryFilter() ?? this.categories()[0]?.id ?? null));
    this.formError.set(null);
    this.editingId.set(0);
    this.showForm();
  }

  protected editProduct(p: Product): void {
    this.draft.set(toProductInput(p));
    this.formError.set(null);
    this.editingId.set(p.id);
    this.showForm();
  }

  /** Attend que le formulaire soit affiché, puis fait défiler jusqu'à lui. */
  private showForm(): void {
    afterNextRender(() => {
      document.querySelector('.product-form')?.scrollIntoView?.({ behavior: 'smooth', block: 'start' });
      document.getElementById('p-name')?.focus({ preventScroll: true });
    }, { injector: this.injector });
  }

  protected closeForm(): void {
    this.editingId.set(null);
  }

  protected setText(field: 'name' | 'description' | 'image' | 'material', value: string): void {
    const text = value.trim();
    this.draft.update((d) => ({ ...d, [field]: field === 'name' ? value : text || null }));
  }

  protected setNumber(field: 'price' | 'stock' | 'categoryId', value: string): void {
    this.draft.update((d) => ({ ...d, [field]: optionalNumber(value) ?? 0 }));
  }

  protected setOptional(field: 'weightKg' | 'maxLoadKg' | 'minimumDoorWidthCm' | 'warrantyMonths', value: string): void {
    this.draft.update((d) => ({ ...d, [field]: optionalNumber(value) }));
  }

  protected setUsage(value: string): void {
    this.draft.update((d) => ({ ...d, usageDuration: value as UsageDuration }));
  }

  protected setInstallation(value: boolean): void {
    this.draft.update((d) => ({ ...d, installationRequired: value }));
  }

  protected toggleNeed(need: AutonomyNeed): void {
    this.draft.update((d) => ({ ...d, needs: toggle(d.needs, need) }));
  }

  protected toggleObstacle(obstacle: Obstacle): void {
    this.draft.update((d) => ({ ...d, obstacles: toggle(d.obstacles, obstacle) }));
  }

  protected saveProduct(): void {
    const input = { ...this.draft(), name: this.draft().name.trim() };
    const problem = productInputError(input);
    if (problem) {
      this.formError.set(problem);
      return;
    }
    const id = this.editingId();
    this.run(
      id ? this.api.updateProduct(id, input) : this.api.createProduct(input),
      id ? `« ${input.name} » modifié.` : `« ${input.name} » ajouté au catalogue.`,
      () => this.closeForm(),
      (msg) => this.formError.set(msg),
    );
  }

  protected deleteProduct(p: Product): void {
    if (!confirm(`Supprimer « ${p.name} » du catalogue ? Cette action est définitive.`)) return;
    this.run(this.api.deleteProduct(p.id), `« ${p.name} » supprimé.`);
  }

  protected setDelta(id: number, value: string): void {
    this.stockDelta.update((all) => ({ ...all, [id]: value }));
  }

  /** sign : +1 pour une reception, -1 pour un retrait. */
  protected adjust(p: Product, sign: 1 | -1): void {
    const quantity = Number(this.stockDelta()[p.id] ?? '1');
    if (!Number.isInteger(quantity) || quantity < 1) {
      this.message.set('Indiquez une quantité entière, au moins 1.');
      return;
    }
    this.run(
      this.api.adjustStock(p.id, sign * quantity),
      sign > 0 ? `${quantity} « ${p.name} » ajouté(s) au stock.` : `${quantity} « ${p.name} » retiré(s) du stock.`,
      () => this.setDelta(p.id, '1'),
    );
  }

  // ---------- Categories ----------
  protected addCategory(): void {
    const name = this.newCategory().trim();
    if (!name) return;
    this.run(this.api.createCategory({ name, description: null }), `Catégorie « ${name} » ajoutée.`, () => this.newCategory.set(''));
  }

  protected startRename(c: StoreCategory): void {
    this.renamingId.set(c.id);
    this.renameValue.set(c.name);
  }

  protected rename(c: StoreCategory): void {
    const name = this.renameValue().trim();
    if (!name || name === c.name) {
      this.renamingId.set(null);
      return;
    }
    this.run(this.api.updateCategory(c.id, { name, description: c.description }), `Catégorie renommée en « ${name} ».`, () =>
      this.renamingId.set(null),
    );
  }

  protected deleteCategory(c: StoreCategory): void {
    if (!confirm(`Supprimer la catégorie « ${c.name} » ?`)) return;
    this.run(this.api.deleteCategory(c.id), `Catégorie « ${c.name} » supprimée.`);
  }

  private run(action: Observable<unknown>, ok: string, after?: () => void, onError?: (msg: string) => void): void {
    this.busy.set(true);
    action.subscribe({
      next: () => {
        this.busy.set(false);
        this.message.set(ok);
        after?.();
        this.load();
      },
      error: (err: HttpErrorResponse) => {
        this.busy.set(false);
        const msg = storeErrorMessage(err, 'L’opération n’a pas abouti.');
        if (onError) onError(msg);
        else this.message.set(msg);
      },
    });
  }
}

function toggle<T>(list: T[], value: T): T[] {
  return list.includes(value) ? list.filter((v) => v !== value) : [...list, value];
}
