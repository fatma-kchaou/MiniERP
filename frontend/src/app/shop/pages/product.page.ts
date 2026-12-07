import { Component, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of, switchMap, tap } from 'rxjs';
import { CartService } from '../cart.service';
import { ShopApiService } from '../shop-api.service';
import { ShopProduct, apiMessage } from '../shop.models';
import { ProductCardComponent } from '../ui/product-card.component';
import { ProductVisualComponent } from '../ui/product-visual.component';
import { ToastService } from '../../core/services/toast.service';

/** Fiche produit : visuel, prix TTC / HT, disponibilité (sans stock exact), quantité, ajout au panier, produits similaires. */
@Component({
  selector: 'shop-product',
  imports: [RouterLink, DecimalPipe, ProductVisualComponent, ProductCardComponent],
  template: `
    <div class="shop-container">
      @if (error()) {
        <div class="empty">
          <span class="material-icons">inventory_2</span>
          <h3>{{ error() }}</h3>
          <a class="btn" routerLink="/boutique/catalogue">Retour au catalogue</a>
        </div>
      } @else if (product(); as p) {
        <nav class="crumbs">
          <a routerLink="/boutique">Accueil</a><span>/</span>
          <a routerLink="/boutique/catalogue" [queryParams]="{ categorie: p.categoryId }">{{ p.categoryName || 'Catalogue' }}</a>
          <span>/</span><span>{{ p.name }}</span>
        </nav>
        <div class="pd">
          <div class="pd-media"><shop-product-visual [imageUrl]="p.imageUrl" [name]="p.name" [category]="p.categoryName" /></div>
          <div class="pd-info">
            <span class="pd-cat">{{ p.categoryName }}</span>
            <h1>{{ p.name }}</h1>
            <div class="pd-price">
              <strong>{{ p.priceTtc | number: '1.3-3' }} DT</strong>
              <span>TTC</span>
            </div>
            @if (!p.available) {
              <p class="stock stock-out"><span class="material-icons">block</span>Rupture de stock</p>
            } @else if (p.fewLeft) {
              <p class="stock stock-few"><span class="material-icons">warning_amber</span>Dernières pièces disponibles</p>
            } @else {
              <p class="stock stock-ok"><span class="material-icons">check_circle</span>En stock</p>
            }
            <p class="pd-desc">{{ p.description }}</p>

            <div class="pd-buy">
              <div class="qty">
                <button type="button" (click)="qty.set(qty() > 1 ? qty() - 1 : 1)" aria-label="Moins">−</button>
                <span>{{ qty() }}</span>
                <button type="button" (click)="qty.set(qty() < 99 ? qty() + 1 : 99)" aria-label="Plus">+</button>
              </div>
              <button type="button" class="btn btn-lg" [disabled]="!p.available" (click)="add(p)">
                <span class="material-icons">add_shopping_cart</span>Ajouter au panier
              </button>
            </div>
            <a class="pd-back" routerLink="/boutique/catalogue">Retour au catalogue <span class="material-icons">arrow_forward</span></a>
          </div>
        </div>

        @if (together().length) {
          <section class="shelf">
            <div class="shelf-head"><h2>Souvent achetés <span>ensemble</span></h2></div>
            <div class="grid grid-5">@for (s of together(); track s.id) { <shop-product-card [product]="s" /> }</div>
          </section>
        }

        @if (similar().length) {
          <section class="shelf">
            <div class="shelf-head"><h2>Produits <span>similaires</span></h2></div>
            <div class="grid grid-5">@for (s of similar(); track s.id) { <shop-product-card [product]="s" /> }</div>
          </section>
        }
      } @else {
        <div class="pd"><div class="pd-media pc-skeleton"></div><div class="pd-info pc-skeleton"></div></div>
      }
    </div>
  `,
})
export class ProductPage {
  private api = inject(ShopApiService);
  private cart = inject(CartService);
  private toast = inject(ToastService);
  private route = inject(ActivatedRoute);

  qty = signal(1);
  error = signal('');
  similar = signal<ShopProduct[]>([]);
  together = signal<ShopProduct[]>([]);

  product = toSignal(
    this.route.paramMap.pipe(
      tap(() => { this.error.set(''); this.qty.set(1); this.similar.set([]); this.together.set([]); }),
      switchMap((p) => this.api.product(Number(p.get('id'))).pipe(
        catchError((e) => {
          this.error.set(e?.status === 404 ? 'Ce produit n\'existe pas ou plus.' : apiMessage(e));
          return of(null);
        }),
      )),
      tap((p) => {
        if (p?.categoryId) {
          this.api.products({ categoryId: p.categoryId, size: 6 })
            .pipe(map((r) => r.items.filter((i) => i.id !== p.id).slice(0, 5)), catchError(() => of([])))
            .subscribe((items) => this.similar.set(items));
        }
        if (p) {
          // US-76 : recommandations calculées par analytics-service, puis fiches du catalogue public
          this.api.recommendations(p.id).pipe(
            switchMap((r) => r.products.length
              ? forkJoin(r.products.map((x) => this.api.product(x.productId).pipe(catchError(() => of(null)))))
              : of([])),
            map((items) => items.filter((i): i is ShopProduct => !!i)),
            catchError(() => of([] as ShopProduct[])),
          ).subscribe((items) => this.together.set(items));
        }
        window.scrollTo({ top: 0 });
      }),
    ),
    { initialValue: null as ShopProduct | null },
  );

  add(p: ShopProduct): void {
    this.cart.add(p, this.qty());
    this.toast.success(`${this.qty()} × ${p.name} ajouté${this.qty() > 1 ? 's' : ''} au panier`);
  }
}
