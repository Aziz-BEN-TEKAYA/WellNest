import { Routes } from '@angular/router';

/** Routes de la Boutique (MS6 Equipment Store), chargees a la demande. */
export const STORE_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./pages/catalog-page/catalog-page').then((m) => m.CatalogPage) },
  {
    path: 'produit/:id',
    title: 'Équipement — WellNest',
    loadComponent: () => import('./pages/product-page/product-page').then((m) => m.ProductPage),
  },
  {
    path: 'panier',
    title: 'Mon panier — WellNest',
    loadComponent: () => import('./pages/cart-page/cart-page').then((m) => m.CartPage),
  },
  {
    path: 'commandes',
    title: 'Mes commandes — WellNest',
    loadComponent: () => import('./pages/orders-page/orders-page').then((m) => m.OrdersPage),
  },
];
