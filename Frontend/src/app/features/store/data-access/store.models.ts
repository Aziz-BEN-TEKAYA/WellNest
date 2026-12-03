/**
 * Modeles de la boutique, alignes sur les DTO du microservice Equipment Store (MS6).
 * Base de l'API : /api/v1/store. Les montants (BigDecimal) arrivent en nombres JSON.
 */

export type AutonomyNeed = 'WALKING_AID' | 'WHEELCHAIR' | 'BALANCE_FALL_PREVENTION' | 'GRIP_DEXTERITY' | 'VISION' | 'HEARING';
export type Obstacle = 'STAIRS' | 'BATHROOM_TOILET' | 'NARROW_DOOR' | 'SLIPPERY_FLOOR' | 'SIT_STAND' | 'REACHING_OBJECTS';
export type UsageDuration = 'TEMPORARY' | 'LONG_TERM' | 'BOTH';
export type ProductSort = 'PRICE_ASC' | 'PRICE_DESC' | 'NEWEST' | 'POPULARITY';
export type OrderStatus = 'PENDING' | 'PAYMENT_FAILED' | 'PAID' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED';
export type DeliveryStatus = 'PREPARING' | 'IN_TRANSIT' | 'DELIVERED';
export type PaymentMethod = 'CASH_ON_DELIVERY' | 'CARD_SIMULATED' | 'BANK_TRANSFER';

export interface StoreCategory {
  id: number;
  name: string;
  description: string | null;
}

export interface Product {
  id: number;
  name: string;
  description: string | null;
  price: number;
  stock: number;
  image: string | null;
  weightKg: number | null;
  widthCm: number | null;
  heightCm: number | null;
  depthCm: number | null;
  foldedWidthCm: number | null;
  minimumDoorWidthCm: number | null;
  material: string | null;
  warrantyMonths: number | null;
  maxLoadKg: number | null;
  installationRequired: boolean;
  usageDuration: UsageDuration | null;
  createdAt: string;
  categoryId: number;
  categoryName: string;
  obstacles: Obstacle[];
  needs: AutonomyNeed[];
}

/** Filtres du catalogue (tous facultatifs, envoyes en parametres de requete). */
export interface ProductFilters {
  categoryId?: number | null;
  keyword?: string | null;
  available?: boolean | null;
  need?: AutonomyNeed | null;
  obstacle?: Obstacle | null;
  sort?: ProductSort | null;
}

export interface CartItem {
  id: number;
  productId: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface Cart {
  id: number;
  userId: string;
  createdAt: string;
  items: CartItem[];
  totalAmount: number;
}

export interface OrderItem {
  id: number;
  productId: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface Order {
  id: number;
  buyerUserId: string;
  beneficiaryUserId: string | null;
  orderDate: string;
  totalAmount: number;
  status: OrderStatus;
  items: OrderItem[];
}

export interface Payment {
  id: number;
  orderId: number;
  amount: number;
  currency: string;
  method: PaymentMethod;
  status: 'PENDING' | 'COMPLETED' | 'FAILED';
  paymentDate: string | null;
}

export interface Delivery {
  id: number;
  orderId: number;
  address: string;
  status: DeliveryStatus;
  trackingNumber: string;
  estimatedDeliveryDate: string | null;
  preparationDate: string | null;
  shippingDate: string | null;
  deliveryDate: string | null;
}

/** Format d'erreur de MS6 (ApiError). */
export interface StoreApiError {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors: Record<string, string> | null;
}
