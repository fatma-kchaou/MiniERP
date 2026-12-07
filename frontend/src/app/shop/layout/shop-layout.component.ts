import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { catchError, filter, map, of } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { CartService } from '../cart.service';
import { ShopApiService } from '../shop-api.service';

/** Gabarit de la boutique : barre d'infos, en-tête (logo, recherche, compte, panier), catégories, pied de page. */
@Component({
  selector: 'shop-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, FormsModule],
  template: `
    <div class="shop">
      <div class="shop-topbar">
        <div class="shop-container shop-topbar-in">
        <span>Bienvenue sur MiniERP Store !</span>
          <nav>
            <span><span class="material-icons">location_on</span>Livraison partout en Tunisie</span>
            <a routerLink="/boutique/mes-commandes"><span class="material-icons">local_shipping</span>Suivre ma commande</a>
            <a routerLink="/boutique/catalogue"><span class="material-icons">sell</span>Toutes les offres</a>
          </nav>
        </div>
      </div>

      <header class="shop-header">
        <div class="shop-container shop-header-in">
          <button type="button" class="shop-burger" (click)="menuOpen.set(!menuOpen())" aria-label="Catégories">
            <span class="material-icons">{{ menuOpen() ? 'close' : 'menu' }}</span>
          </button>
          <a routerLink="/boutique" class="shop-logo"><span class="shop-mark"><i></i><i></i><i></i><i></i></span>MiniERP <b>Boutique</b></a>
          <nav class="shop-main-nav" aria-label="Navigation boutique">
            <a routerLink="/boutique" routerLinkActive="active" [routerLinkActiveOptions]="{exact:true}">Accueil</a>
            <a routerLink="/boutique/catalogue" routerLinkActive="active">Catalogue</a>
          </nav>

          <div class="shop-actions">
            @if (customerName()) {
              <div class="shop-account">
                <button type="button" class="shop-action" (click)="accountOpen.set(!accountOpen())">
                  <span class="material-icons">person</span><span class="shop-action-label">{{ customerName() }}</span>
                </button>
                @if (accountOpen()) {
                  <div class="shop-menu" (click)="accountOpen.set(false)">
                    <a routerLink="/boutique/mes-commandes"><span class="material-icons">receipt_long</span>Mes commandes</a>
                    <button type="button" (click)="logout()"><span class="material-icons">logout</span>Déconnexion</button>
                  </div>
                }
              </div>
            } @else {
              <a routerLink="/boutique/connexion" class="shop-action"><span class="material-icons">person_outline</span><span class="shop-action-label">Mon compte</span></a>
            }
            <form class="shop-search compact" (ngSubmit)="search()" role="search"><input name="q" [(ngModel)]="query" placeholder="Rechercher…" aria-label="Rechercher" /><button type="submit" aria-label="Rechercher"><span class="material-icons">search</span></button></form>
            <a routerLink="/boutique/panier" class="shop-action shop-cart" aria-label="Panier">
              <span class="material-icons">shopping_cart</span>
              @if (cart.count()) { <span class="shop-cart-count">{{ cart.count() }}</span> }
              <span class="shop-action-label">Panier</span>
            </a>
          </div>
        </div>

      </header>

      <main class="shop-main">
        <router-outlet />
      </main>

      <footer class="shop-footer">
        <div class="shop-container shop-footer-in">
          <div><div class="shop-footer-logo">MiniERP Boutique</div><p>Une expérience d’achat sobre, reliée à votre espace MiniERP Cloud.</p></div>
          <div>
            <h4>Catégories populaires</h4>
            <ul>
              @for (c of categories().slice(0, 7); track c.id) {
                <li><a routerLink="/boutique/catalogue" [queryParams]="{ categorie: c.id }">{{ c.name }}</a></li>
              }
            </ul>
          </div>
          <div>
            <h4>Votre espace</h4>
            <ul>
              <li><a routerLink="/boutique/mes-commandes">Mes commandes</a></li>
              <li><a routerLink="/boutique/panier">Mon panier</a></li>
              <li><a routerLink="/boutique/connexion">Se connecter</a></li>
              <li><a routerLink="/boutique/inscription">Créer un compte</a></li>
            </ul>
          </div>
        </div>
        <div class="shop-footer-copy">© {{ year }} {{ brand }} — boutique en ligne de MiniERP Cloud</div>
      </footer>
    </div>
  `,
})
export class ShopLayoutComponent {
  readonly brand = 'MiniERP Boutique';
  readonly year = new Date().getFullYear();
  readonly cart = inject(CartService);
  private api = inject(ShopApiService);
  private auth = inject(AuthService);
  private router = inject(Router);

  query = '';
  menuOpen = signal(false);
  accountOpen = signal(false);
  categories = toSignal(this.api.categories().pipe(catchError(() => of([]))), { initialValue: [] });

  private url = toSignal(
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd), map(() => this.router.url)),
    { initialValue: this.router.url },
  );
  onCatalog = computed(() => this.url().startsWith('/boutique/catalogue'));
  activeCategory = computed(() => {
    if (!this.onCatalog()) return null;
    const id = this.router.parseUrl(this.url()).queryParams['categorie'];
    return id ? Number(id) : null;
  });
  /** Incrémenté à la déconnexion : force le recalcul même si l'on reste sur la même page. */
  private session = signal(0);
  customerName = computed(() => {
    this.session();
    this.url(); // recalculé à chaque navigation (connexion / déconnexion)
    return this.auth.isLoggedIn() && this.auth.hasRole('CUSTOMER') ? this.auth.getUsername().split(' ')[0] : null;
  });

  search(): void {
    const q = this.query.trim();
    this.router.navigate(['/boutique/catalogue'], { queryParams: q ? { q } : {} });
  }

  logout(): void {
    ['token', 'refreshToken', 'username', 'email', 'role'].forEach((k) => localStorage.removeItem(k));
    this.accountOpen.set(false);
    this.session.update((n) => n + 1);   // « Fatma » disparaît tout de suite, même sur la page d'accueil
    this.router.navigate(['/boutique']);
  }
}
