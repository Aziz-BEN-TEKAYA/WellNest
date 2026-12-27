import { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/role.guard';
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

  {
    path: 'kit',
    title: 'Composer mon kit — WellNest',
    loadComponent: () => import('./pages/kit-page/kit-page').then((m) => m.KitPage),
  },

  {
    path: 'tableau-de-bord',
    title: 'Tableau de bord — WellNest',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () => import('./pages/dashboard-page/dashboard-page').then((m) => m.DashboardPage),
  },
  {
    path: 'gestion',
    title: 'Gérer le catalogue — WellNest',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () => import('./pages/catalog-admin-page/catalog-admin-page').then((m) => m.CatalogAdminPage),
  },
  {
    path: 'livraisons',
    title: 'Livraisons — WellNest',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () => import('./pages/deliveries-page/deliveries-page').then((m) => m.DeliveriesPage),
  },

];
