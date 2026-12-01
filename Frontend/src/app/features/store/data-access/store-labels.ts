import { HttpErrorResponse } from '@angular/common/http';
import { AutonomyNeed, DeliveryStatus, Obstacle, OrderStatus, PaymentMethod, StoreApiError, UsageDuration } from './store.models';

/** Libelles en francais des valeurs envoyees par MS6. */

export const NEED_LABELS: Record<AutonomyNeed, string> = {
  WALKING_AID: 'Marcher',
  WHEELCHAIR: 'Fauteuil roulant',
  BALANCE_FALL_PREVENTION: 'Équilibre, éviter les chutes',
  GRIP_DEXTERITY: 'Saisir les objets',
  VISION: 'Mieux voir',
  HEARING: 'Mieux entendre',
};

export const OBSTACLE_LABELS: Record<Obstacle, string> = {
  STAIRS: 'Escaliers',
  BATHROOM_TOILET: 'Salle de bain, toilettes',
  NARROW_DOOR: 'Portes étroites',
  SLIPPERY_FLOOR: 'Sol glissant',
  SIT_STAND: "S'asseoir, se lever",
  REACHING_OBJECTS: 'Attraper des objets',
};

export const USAGE_LABELS: Record<UsageDuration, string> = {
  TEMPORARY: 'Usage temporaire',
  LONG_TERM: 'Usage durable',
  BOTH: 'Temporaire ou durable',
};

export const ORDER_STATUS_LABELS: Record<OrderStatus, string> = {
  PENDING: 'En attente de paiement',
  PAYMENT_FAILED: 'Paiement refusé',
  PAID: 'Payée',
  SHIPPED: 'Expédiée',
  DELIVERED: 'Livrée',
  CANCELLED: 'Annulée',
};

export const DELIVERY_STATUS_LABELS: Record<DeliveryStatus, string> = {
  PREPARING: 'En préparation',
  IN_TRANSIT: 'En route',
  DELIVERED: 'Livrée',
};

export const PAYMENT_METHODS: { value: PaymentMethod; label: string }[] = [
  { value: 'CASH_ON_DELIVERY', label: 'À la livraison' },
  { value: 'CARD_SIMULATED', label: 'Carte bancaire' },
  { value: 'BANK_TRANSFER', label: 'Virement' },
];

const PRICE_FORMAT = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'TND', minimumFractionDigits: 3 });

/** 125.5 -> « 125,500 TND » (le dinar compte 1000 millimes). */
export function formatPrice(amount: number | null | undefined): string {
  return PRICE_FORMAT.format(amount ?? 0);
}

/** Message lisible a partir d'une erreur HTTP de MS6. */
export function storeErrorMessage(err: HttpErrorResponse, fallback: string): string {
  if (err.status === 0 || err.status === 502 || err.status === 503 || err.status === 504) {
    return "La boutique ne répond pas pour le moment. Vérifiez qu'elle est lancée, puis réessayez.";
  }
  const body = err.error as Partial<StoreApiError> | null;
  if (body?.fieldErrors && Object.keys(body.fieldErrors).length) return Object.values(body.fieldErrors).join(' ');
  return body?.message ?? fallback;
}
