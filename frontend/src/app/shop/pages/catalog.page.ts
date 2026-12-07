import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { catchError, map, of, switchMap, tap } from 'rxjs';
import { ShopApiService } from '../shop-api.service';
import { ShopPage, apiMessage } from '../shop.models';
import { ProductCardComponent } from '../ui/product-card.component';

const SORTS = [
  { value: 'name', label: 'Nom (A → Z)' },
  { value: 'priceAsc', label: 'Prix croissant' },
  { value: 'priceDesc', label: 'Prix décroissant' },
  { value: 'newest', label: 'Nouveautés' },
];

/** Catalogue : filtre par catégorie, recherche, tri et pagination, tous portés par l'URL (partageable). */
@Component({
  selector: 'shop-catalog',
  imports: [RouterLink, FormsModule, ProductCardComponent],
  template: `
    <div class="shop-container catalog">
      <section class="catalog-main">
        <div class="catalog-head"><div><span class="catalog-kicker">Boutique · Collections</span><h1>Le catalogue.</h1><p>Découvrez les articles réellement disponibles.</p></div>@if(page();as p){<strong>{{p.totalItems}} référence(s)</strong>}</div>
        <form class="catalog-search" (ngSubmit)="applySearch()"><span class="material-icons">search</span><input name="search" [(ngModel)]="searchTerm" placeholder="Rechercher un produit…"/><button type="submit">Rechercher</button></form>
      <nav class="catalog-side" aria-label="Catégories">
        <a routerLink="." [queryParams]="{ q: q() || null }" [class.active]="!categoryId()">
          Toutes
        </a>
        @for (c of categories(); track c.id) {
          <a routerLink="." [queryParams]="{ categorie: c.id, q: q() || null, tri: sort() !== 'name' ? sort() : null }"
             [class.active]="categoryId() === c.id">
            {{ c.name }} <span>{{ c.productCount }}</span>
          </a>
        }
      </nav>
        <div class="catalog-tools"><div><strong>{{ title() }}</strong>@if(q()){<a routerLink="." [queryParams]="{categorie:categoryId()}">Effacer la recherche</a>}</div>
          <label class="catalog-sort">Trier par
            <select [value]="sort()" (change)="setSort($any($event.target).value)">
              @for (s of sorts; track s.value) { <option [value]="s.value">{{ s.label }}</option> }
            </select>
          </label>
        </div>

        @if (error()) {
          <div class="shop-alert"><span class="material-icons">cloud_off</span>{{ error() }}</div>
        }

        @if (loading()) {
          <div class="grid grid-4">@for (i of [1, 2, 3, 4, 5, 6, 7, 8]; track i) { <div class="pc pc-skeleton"></div> }</div>
        } @else if (page()?.items?.length) {
          <div class="grid grid-4">
            @for (p of page()!.items; track p.id) { <shop-product-card [product]="p" /> }
          </div>
          @if (page()!.totalPages > 1) {
            <nav class="pager" aria-label="Pagination">
              <button type="button" [disabled]="page()!.page === 0" (click)="goTo(page()!.page - 1)">
                <span class="material-icons">chevron_left</span></button>
              @for (n of pages(); track n) {
                <button type="button" [class.on]="n === page()!.page" (click)="goTo(n)">{{ n + 1 }}</button>
              }
              <button type="button" [disabled]="page()!.page >= page()!.totalPages - 1" (click)="goTo(page()!.page + 1)">
                <span class="material-icons">chevron_right</span></button>
            </nav>
          }
        } @else if (!error()) {
          <div class="empty">
            <span class="material-icons">search_off</span>
            <h3>Aucun produit trouvé</h3>
            <p>Essayez un autre mot-clé ou une autre catégorie.</p>
            <a class="btn" routerLink="/boutique/catalogue">Voir tout le catalogue</a>
          </div>
        }
      </section>
    </div>
  `,
})
export class CatalogPage {
  private api = inject(ShopApiService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  readonly sorts = SORTS;
  searchTerm = '';

  loading = signal(true);
  error = signal('');
  categories = toSignal(this.api.categories().pipe(catchError(() => of([]))), { initialValue: [] });

  private params = toSignal(this.route.queryParamMap, { requireSync: true });
  categoryId = computed(() => (this.params().get('categorie') ? Number(this.params().get('categorie')) : null));
  q = computed(() => this.params().get('q') ?? '');
  sort = computed(() => this.params().get('tri') ?? 'name');

  page = toSignal(
    this.route.queryParamMap.pipe(
      tap(() => { this.loading.set(true); this.error.set(''); }),
      switchMap((p) => this.api.products({
        categoryId: p.get('categorie') ? Number(p.get('categorie')) : null,
        q: p.get('q'), sort: p.get('tri'), page: Number(p.get('page') ?? 0), size: 12,
      }).pipe(catchError((e) => { this.error.set(apiMessage(e, 'Impossible de charger le catalogue')); return of(null); }))),
      tap(() => this.loading.set(false)),
    ),
    { initialValue: null as ShopPage | null },
  );

  title = computed(() => {
    const id = this.categoryId();
    return id ? this.categories().find((c) => c.id === id)?.name ?? 'Catalogue' : 'Tous les produits';
  });

  pages = computed(() => Array.from({ length: this.page()?.totalPages ?? 0 }, (_, i) => i));

  setSort(tri: string): void {
    this.router.navigate([], { relativeTo: this.route, queryParams: { tri: tri === 'name' ? null : tri, page: null }, queryParamsHandling: 'merge' });
  }

  goTo(n: number): void {
    this.router.navigate([], { relativeTo: this.route, queryParams: { page: n || null }, queryParamsHandling: 'merge' });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  applySearch(): void {
    // Une nouvelle recherche porte sur TOUT le catalogue (on quitte la catégorie sélectionnée).
    this.router.navigate([], { relativeTo: this.route, queryParams: { q: this.searchTerm.trim() || null, categorie: null, page: null }, queryParamsHandling: 'merge' });
  }
}
