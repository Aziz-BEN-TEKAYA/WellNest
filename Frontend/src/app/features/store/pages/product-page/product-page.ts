import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Icon, Notice } from '../../../../shared/ui';
import { CartStore } from '../../data-access/cart.store';
import { StoreApiService } from '../../data-access/store-api.service';
import { NEED_LABELS, OBSTACLE_LABELS, USAGE_LABELS, formatPrice, storeErrorMessage } from '../../data-access/store-labels';
import { Product } from '../../data-access/store.models';

/** Fiche d'un equipement : description, caracteristiques utiles au logement, choix de la quantite. */
@Component({
  selector: 'wn-product-page',
  imports: [RouterLink, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './product-page.html',
  styleUrl: './product-page.scss',
})
export class ProductPage implements OnInit {
  /** Parametre de route :id (liaison des entrees du routeur activee dans app.config). */
  readonly id = input.required<string>();

  private readonly api = inject(StoreApiService);
  private readonly cartStore = inject(CartStore);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly product = signal<Product | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly added = signal(false);
  protected readonly adding = signal(false);
  protected readonly quantity = signal(1);

  protected readonly formatPrice = formatPrice;
  protected readonly needLabels = NEED_LABELS;
  protected readonly obstacleLabels = OBSTACLE_LABELS;
  protected readonly usageLabels = USAGE_LABELS;

  /** Caracteristiques affichees seulement si MS6 les renseigne. */
  protected readonly specs = computed(() => {
    const p = this.product();
    if (!p) return [];
    const rows: [string, string][] = [];
    if (p.widthCm && p.heightCm && p.depthCm) rows.push(['Dimensions (L × H × P)', `${p.widthCm} × ${p.heightCm} × ${p.depthCm} cm`]);
    if (p.foldedWidthCm) rows.push(['Largeur pliée', `${p.foldedWidthCm} cm`]);
    if (p.minimumDoorWidthCm) rows.push(['Passe dans une porte de', `${p.minimumDoorWidthCm} cm minimum`]);
    if (p.weightKg) rows.push(['Poids', `${p.weightKg} kg`]);
    if (p.maxLoadKg) rows.push(['Charge maximale', `${p.maxLoadKg} kg`]);
    if (p.material) rows.push(['Matériau', p.material]);
    if (p.warrantyMonths) rows.push(['Garantie', `${p.warrantyMonths} mois`]);
    if (p.usageDuration) rows.push(['Durée d’usage', USAGE_LABELS[p.usageDuration]]);
    rows.push(['Installation', p.installationRequired ? 'Installation nécessaire' : 'Prêt à l’emploi']);
    return rows;
  });

  ngOnInit(): void {
    this.api
      .product(Number(this.id()))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (p) => this.product.set(p),
        error: (err: HttpErrorResponse) => this.error.set(storeErrorMessage(err, 'Cet équipement est introuvable.')),
      });
  }

  protected changeQuantity(delta: number): void {
    const max = this.product()?.stock ?? 1;
    this.quantity.update((q) => Math.min(Math.max(q + delta, 1), Math.max(max, 1)));
  }

  protected addToCart(): void {
    const p = this.product();
    if (!p) return;
    this.adding.set(true);
    this.cartStore.add(p.id, this.quantity()).subscribe({
      next: () => {
        this.adding.set(false);
        this.added.set(true);
      },
      error: (err: HttpErrorResponse) => {
        this.adding.set(false);
        this.error.set(storeErrorMessage(err, "L'équipement n'a pas pu être ajouté."));
      },
    });
  }
}
