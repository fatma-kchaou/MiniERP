import { Routes } from '@angular/router';
import { customerGuard } from './customer.guard';
import { ShopLayoutComponent } from './layout/shop-layout.component';

/** Boutique en ligne (publique) : /boutique/... — chargée à la demande, indépendante de l'ERP. */
export const SHOP_ROUTES: Routes = [
  {
    path: '',
    component: ShopLayoutComponent,
    children: [
      { path: '', title: 'Boutique', loadComponent: () => import('./pages/home.page').then((m) => m.HomePage) },
      { path: 'catalogue', title: 'Catalogue', loadComponent: () => import('./pages/catalog.page').then((m) => m.CatalogPage) },
      { path: 'produit/:id', title: 'Produit', loadComponent: () => import('./pages/product.page').then((m) => m.ProductPage) },
      { path: 'panier', title: 'Panier', loadComponent: () => import('./pages/cart.page').then((m) => m.CartPage) },
      {
        path: 'connexion', title: 'Connexion', data: { mode: 'login' },
        loadComponent: () => import('./pages/account.page').then((m) => m.AccountPage),
      },
      {
        path: 'inscription', title: 'Créer un compte', data: { mode: 'register' },
        loadComponent: () => import('./pages/account.page').then((m) => m.AccountPage),
      },
      {
        path: 'commande', title: 'Commande', canActivate: [customerGuard],
        loadComponent: () => import('./pages/checkout.page').then((m) => m.CheckoutPage),
      },
      {
        path: 'commande/confirmation/:id', title: 'Commande confirmée', canActivate: [customerGuard],
        loadComponent: () => import('./pages/orders.page').then((m) => m.ConfirmationPage),
      },
      {
        path: 'mes-commandes', title: 'Mes commandes', canActivate: [customerGuard],
        loadComponent: () => import('./pages/orders.page').then((m) => m.OrdersPage),
      },
      { path: '**', redirectTo: '' },
    ],
  },
];
