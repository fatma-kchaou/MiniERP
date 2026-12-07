import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, map, of, switchMap } from 'rxjs';
import { ShopApiService } from '../shop-api.service';
import { ShopCategory, ShopProduct } from '../shop.models';
import { ProductCardComponent } from '../ui/product-card.component';
import { categoryIcon, categoryTint } from '../ui/product-visual.component';

interface Slide { kicker: string; title: string; offer: string; icon: string; categoryId?: number; }

/** Accueil : bannière défilante, meilleures offres, catégories, nouveautés et bannières par catégorie. */
@Component({
  selector: 'shop-home',
  imports: [RouterLink, ProductCardComponent],
  template: `
    <div class="shop-container">
      <section class="hero" aria-roledescription="carrousel">
        <button type="button" class="hero-nav prev" (click)="go(-1)" aria-label="Précédent"><span class="material-icons">chevron_left</span></button>
        @if (slides()[slide()]; as s) {
          <a class="hero-slide" routerLink="/boutique/catalogue" [queryParams]="s.categoryId ? { categorie: s.categoryId } : {}">
            <div class="hero-text">
              <span class="hero-kicker">La boutique · Collections</span>
              <h1>Le plaisir de choisir.</h1>
              <p class="hero-offer">Explorez les collections réellement disponibles dans votre catalogue.</p>
              <span class="hero-cta">Découvrir le catalogue <span class="material-icons">arrow_forward</span></span>
            </div>
            <div class="hero-art"><span class="material-icons">{{ s.icon }}</span></div>
          </a>
        }
        <button type="button" class="hero-nav next" (click)="go(1)" aria-label="Suivant"><span class="material-icons">chevron_right</span></button>
        <div class="hero-dots">
          @for (s of slides(); track $index) {
            <button type="button" [class.on]="$index === slide()" (click)="slide.set($index)" [attr.aria-label]="'Diapositive ' + ($index + 1)"></button>
          }
        </div>
      </section>

      @if (error()) {
        <div class="shop-alert"><span class="material-icons">cloud_off</span>{{ error() }}</div>
      }

      <section class="shelf">
        <div class="shelf-head">
          <h2>À <span>découvrir.</span></h2>
          <a routerLink="/boutique/catalogue" [queryParams]="featured() ? { categorie: featured()!.id } : {}">Voir tout<span class="material-icons">chevron_right</span></a>
        </div>
        <div class="grid grid-5">
          @for (p of featuredProducts(); track p.id) { <shop-product-card [product]="p" /> }
          @empty { @for (i of skeleton; track i) { <div class="pc pc-skeleton"></div> } }
        </div>
      </section>

      <section class="shelf">
        <div class="shelf-head">
          <h2>Achetez par <span>catégorie</span></h2>
          <a routerLink="/boutique/catalogue">Voir tout<span class="material-icons">chevron_right</span></a>
        </div>
        <div class="cat-row">
          @for (c of categories(); track c.id) {
            <a class="cat-bubble" routerLink="/boutique/catalogue" [queryParams]="{ categorie: c.id }">
              <span class="cat-circle" [style.background]="tint(c.name)"><span class="material-icons">{{ icon(c.name) }}</span></span>
              <span>{{ c.name }}</span>
            </a>
          }
        </div>
      </section>

      <section class="shelf">
        <div class="shelf-head">
          <h2>Nos <span>univers</span></h2>
          <a routerLink="/boutique/catalogue">Voir tout<span class="material-icons">chevron_right</span></a>
        </div>
        <div class="promo-row">
          @for (c of categories().slice(0, 3); track c.id; let i = $index) {
            <a [class]="'promo promo-' + i" routerLink="/boutique/catalogue" [queryParams]="{ categorie: c.id }">
              <span class="promo-tag">{{ c.name }}</span>
              <strong>{{ c.productCount }} produit{{ c.productCount > 1 ? 's' : '' }}</strong>
              <span class="promo-cta">Découvrir</span>
              <span class="material-icons promo-icon">{{ icon(c.name) }}</span>
            </a>
          }
        </div>
      </section>

      <section class="shelf">
        <div class="shelf-head">
          <h2>Dernières <span>références.</span></h2>
          <a routerLink="/boutique/catalogue" [queryParams]="{ tri: 'newest' }">Voir tout<span class="material-icons">chevron_right</span></a>
        </div>
        <div class="grid grid-6">
          @for (p of newest(); track p.id) { <shop-product-card [product]="p" /> }
        </div>
      </section>
    </div>
  `,
})
export class HomePage {
  private api = inject(ShopApiService);
  readonly skeleton = [1, 2, 3, 4, 5];
  readonly icon = categoryIcon;
  readonly tint = categoryTint;
  error = signal('');
  slide = signal(0);

  categories = toSignal(this.api.categories().pipe(catchError(() => {
    this.error.set('Le catalogue est momentanément indisponible. Réessayez dans un instant.');
    return of([]);
  })), { initialValue: [] });

  /** Catégorie mise en avant : celle qui a le plus de produits. */
  featured = computed<ShopCategory | null>(() => [...this.categories()].sort((a, b) => b.productCount - a.productCount)[0] ?? null);

  featuredProducts = toSignal(
    this.api.categories().pipe(
      map((cats) => [...cats].sort((a, b) => b.productCount - a.productCount)[0]),
      switchMap((c) => this.api.products({ categoryId: c?.id, size: 5, sort: 'priceDesc' })),
      map((p) => p.items),
      catchError(() => of([] as ShopProduct[])),
    ),
    { initialValue: [] as ShopProduct[] },
  );

  newest = toSignal(
    this.api.products({ size: 6, sort: 'newest' }).pipe(map((p) => p.items), catchError(() => of([] as ShopProduct[]))),
    { initialValue: [] as ShopProduct[] },
  );

  slides = computed<Slide[]>(() => {
    const cats = this.categories();
    const base: Slide[] = [
      { kicker: 'Les meilleures offres en ligne', title: 'NOUVELLE COLLECTION', offer: 'Livraison offerte dès 300 DT', icon: 'local_mall' },
    ];
    return base.concat(cats.slice(0, 4).map((c) => ({
      kicker: `Meilleurs prix sur ${c.name.toLowerCase()}`,
      title: c.name.toUpperCase() + '.',
      offer: c.description || `${c.productCount} produits disponibles`,
      icon: categoryIcon(c.name),
      categoryId: c.id,
    })));
  });

  constructor() {
    const timer = setInterval(() => this.go(1), 6000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  go(step: number): void {
    const n = this.slides().length || 1;
    this.slide.set((this.slide() + step + n) % n);
  }
}
