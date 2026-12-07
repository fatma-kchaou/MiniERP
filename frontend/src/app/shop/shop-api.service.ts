import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, shareReplay } from 'rxjs';
import { environment } from '../../environments/environment';
import { Order, OrderRequest, ShopCategory, ShopPage, ShopProduct } from './shop.models';

export interface CatalogQuery {
  categoryId?: number | null;
  q?: string | null;
  sort?: string | null;
  page?: number;
  size?: number;
}

/** Appels de la boutique : catalogue public (inventory-service) et commandes (sales-service), via la gateway. */
@Injectable({ providedIn: 'root' })
export class ShopApiService {
  private http = inject(HttpClient);
  private base = environment.apiUrl;
  private categories$?: Observable<ShopCategory[]>;

  products(query: CatalogQuery): Observable<ShopPage> {
    let params = new HttpParams()
      .set('page', String(query.page ?? 0))
      .set('size', String(query.size ?? 12));
    if (query.categoryId) params = params.set('categoryId', String(query.categoryId));
    if (query.q) params = params.set('q', query.q);
    if (query.sort) params = params.set('sort', query.sort);
    return this.http.get<ShopPage>(`${this.base}/catalog/products`, { params });
  }

  product(id: number): Observable<ShopProduct> {
    return this.http.get<ShopProduct>(`${this.base}/catalog/products/${id}`);
  }

  /** Les catégories changent peu : une seule requête par visite. */
  categories(): Observable<ShopCategory[]> {
    this.categories$ ??= this.http.get<ShopCategory[]>(`${this.base}/catalog/categories`).pipe(shareReplay(1));
    return this.categories$;
  }

  /** US-76 : produits souvent achetés avec celui-ci (analytics-service, public). */
  recommendations(productId: number, limit = 5): Observable<{ productId: number; products: { productId: number; name: string; timesBoughtTogether: number }[] }> {
    return this.http.get<any>(`${this.base}/recommendations/${productId}`, { params: { limit } });
  }

  placeOrder(req: OrderRequest): Observable<Order> {
    return this.http.post<Order>(`${this.base}/orders`, req);
  }

  myOrders(): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.base}/orders/me`);
  }

  order(id: number): Observable<Order> {
    return this.http.get<Order>(`${this.base}/orders/${id}`);
  }

  cancelOrder(id: number): Observable<Order> {
    return this.http.patch<Order>(`${this.base}/orders/${id}/cancel`, {});
  }
}
