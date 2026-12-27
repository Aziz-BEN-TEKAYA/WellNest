import { OrderStatus, Product, ProductInput } from './store.models';

/** Fonctions de l'espace administrateur de la boutique (catalogue et livraisons), sans appel HTTP. */

/** Etape suivante de livraison autorisee par MS6 (OrderService.advance), ou null. */
export function nextDeliveryStep(status: OrderStatus): { status: OrderStatus; label: string } | null {
  switch (status) {
    case 'PAID':
      return { status: 'PREPARING', label: 'Commencer la préparation' };
    case 'PREPARING':
      return { status: 'SHIPPED', label: 'Marquer comme expédiée' };
    case 'SHIPPED':
      return { status: 'DELIVERED', label: 'Marquer comme livrée' };
    default:
      return null;
  }
}

/** Commandes qui attendent une action de l'administrateur, d'abord. */
export const DELIVERY_ORDER: Record<OrderStatus, number> = {
  PAID: 0, PREPARING: 1, SHIPPED: 2, PENDING: 3, PAYMENT_FAILED: 4, DELIVERED: 5, CANCELLED: 6,
};

/** Formulaire vide pour un nouveau produit. */
export function emptyProduct(categoryId: number | null): ProductInput {
  return {
    name: '', description: null, price: 0, stock: 0, image: null,
    weightKg: null, widthCm: null, heightCm: null, depthCm: null, foldedWidthCm: null, minimumDoorWidthCm: null,
    material: null, warrantyMonths: null, maxLoadKg: null, installationRequired: false, usageDuration: 'BOTH',
    categoryId: categoryId ?? 0, obstacles: [], needs: [],
  };
}

/** Produit existant -> formulaire : les champs non affiches (dimensions) sont gardes tels quels. */
export function toProductInput(p: Product): ProductInput {
  return {
    name: p.name, description: p.description, price: p.price, stock: p.stock, image: p.image,
    weightKg: p.weightKg, widthCm: p.widthCm, heightCm: p.heightCm, depthCm: p.depthCm,
    foldedWidthCm: p.foldedWidthCm, minimumDoorWidthCm: p.minimumDoorWidthCm, material: p.material,
    warrantyMonths: p.warrantyMonths, maxLoadKg: p.maxLoadKg, installationRequired: p.installationRequired,
    usageDuration: p.usageDuration, categoryId: p.categoryId, obstacles: [...p.obstacles], needs: [...p.needs],
  };
}

/** Controles faits avant l'envoi (MS6 refait les siens) ; null si tout va bien. */
export function productInputError(input: ProductInput): string | null {
  if (!input.name.trim()) return 'Indiquez le nom du produit.';
  if (!input.categoryId) return 'Choisissez une catégorie.';
  if (!(input.price > 0)) return 'Le prix doit être supérieur à 0.';
  if (!Number.isInteger(input.stock) || input.stock < 0) return 'Le stock doit être un nombre entier positif.';
  return null;
}

/** Champ numerique facultatif : vide -> null. */
export function optionalNumber(value: string): number | null {
  if (value.trim() === '') return null;
  const n = Number(value.replace(',', '.'));
  return Number.isFinite(n) ? n : null;
}
