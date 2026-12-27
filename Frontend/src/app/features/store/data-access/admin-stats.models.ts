import { OrderStatusCode } from './admin-stats.status';

export interface AdminStats {
  revenue: number;
  paidOrders: number;
  ordersByStatus: { status: OrderStatusCode; count: number }[];
  lowStockThreshold: number;
  lowStockProducts: { productId: number; name: string; stock: number }[];
  topProducts: { productId: number; name: string; quantity: number; revenue: number }[];
  salesByCategory: { categoryId: number; categoryName: string; quantity: number; revenue: number }[];
}
