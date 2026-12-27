export type OrderStatusCode =
  | 'PENDING' | 'PAID' | 'PREPARING' | 'SHIPPED' | 'DELIVERED' | 'PAYMENT_FAILED' | 'CANCELLED';

export const STATUS_LABELS: Record<OrderStatusCode, string> = {
  PENDING: 'En attente',
  PAID: 'Payée',
  PREPARING: 'En préparation',
  SHIPPED: 'Expédiée',
  DELIVERED: 'Livrée',
  PAYMENT_FAILED: 'Paiement refusé',
  CANCELLED: 'Annulée',
};
