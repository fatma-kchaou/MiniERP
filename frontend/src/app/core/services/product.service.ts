import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Category } from './category.service';

/** Produit tel qu'utilisé par les écrans (adapté depuis ProductResponse d'inventory-service). */
export interface Product {
  id?: number;
  sku?: string;
  name: string;
  description?: string;
  category?: Category;
  /** Ancien nom du champ « code-barres » : c'est le SKU d'inventory-service. */
  barcode?: string;
  imageUrl?: string;
  price: number;
  costPrice?: number;
  stockQuantity: number;
  minStockLevel?: number;
  lowStock?: boolean;
}

/** JSON renvoyé par GET /api/v1/products (inventory-service). */
interface ProductResponse {
  id: number;
  sku: string;
  name: string;
  description?: string;
  price: number;
  costPrice?: number;
  stockQuantity: number;
  minStockLevel?: number;
  lowStock: boolean;
  categoryId?: number;
  categoryName?: string;
  imageUrl?: string;
}

export interface StockAlert {
  id: number;
  name: string;
  currentStock: number;
  minStockLevel: number;
  category?: string;
  severity: 'critical' | 'high' | 'medium';
  shortage: number;
}

@Injectable({
  providedIn: 'root',
})
export class ProductService {
  private apiUrl = `${environment.apiUrl}/products`;

  constructor(private http: HttpClient) {}

  private static toProduct(p: ProductResponse): Product {
    return {
      id: p.id,
      sku: p.sku,
      barcode: p.sku,
      name: p.name,
      description: p.description,
      price: Number(p.price),
      costPrice: p.costPrice != null ? Number(p.costPrice) : undefined,
      stockQuantity: p.stockQuantity,
      minStockLevel: p.minStockLevel,
      lowStock: p.lowStock,
      category: p.categoryId ? { id: p.categoryId, name: p.categoryName || '' } : undefined,
      imageUrl: p.imageUrl || undefined,
    };
  }

  /** Corps attendu par POST/PUT /api/v1/products (ProductRequest). */
  private static toRequest(p: any) {
    return {
      sku: (p.sku || p.barcode || '').trim(),
      name: p.name,
      description: p.description || null,
      price: p.price,
      costPrice: p.costPrice ?? null,
      stockQuantity: p.stockQuantity ?? 0,
      minStockLevel: p.minStockLevel ?? 0,
      categoryId: p.category?.id ?? p.categoryId ?? null,
      // toujours envoyée : sinon une modification depuis l'ERP effaçait l'image de la boutique
      imageUrl: (p.imageUrl || '').trim() || null,
    };
  }

  getAllProducts(): Observable<Product[]> {
    return this.http.get<ProductResponse[]>(this.apiUrl).pipe(map((l) => l.map(ProductService.toProduct)));
  }

  getProductById(id: number): Observable<Product> {
    return this.http.get<ProductResponse>(`${this.apiUrl}/${id}`).pipe(map(ProductService.toProduct));
  }

  /** Recherche par SKU (le « code-barres » scanné en caisse). */
  getProductByBarcode(barcode: string): Observable<Product | undefined> {
    const params = new HttpParams().set('search', barcode);
    return this.http.get<ProductResponse[]>(this.apiUrl, { params }).pipe(
      map((l) => l.find((p) => p.sku.toLowerCase() === barcode.toLowerCase())),
      map((p) => (p ? ProductService.toProduct(p) : undefined))
    );
  }

  getProductsByCategory(categoryId: number): Observable<Product[]> {
    const params = new HttpParams().set('categoryId', categoryId);
    return this.http.get<ProductResponse[]>(this.apiUrl, { params }).pipe(map((l) => l.map(ProductService.toProduct)));
  }

  createProduct(product: Product | any): Observable<Product> {
    return this.http.post<ProductResponse>(this.apiUrl, ProductService.toRequest(product)).pipe(map(ProductService.toProduct));
  }

  updateProduct(id: number, product: Product | any): Observable<Product> {
    return this.http.put<ProductResponse>(`${this.apiUrl}/${id}`, ProductService.toRequest(product)).pipe(map(ProductService.toProduct));
  }

  deleteProduct(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  getLowStockProducts(): Observable<Product[]> {
    const params = new HttpParams().set('lowStock', true);
    return this.http.get<ProductResponse[]>(this.apiUrl, { params }).pipe(map((l) => l.map(ProductService.toProduct)));
  }

  /** Alertes calculées à partir des produits en stock bas (stock ≤ seuil). */
  getStockAlerts(): Observable<StockAlert[]> {
    return this.getLowStockProducts().pipe(
      map((list) =>
        list
          .map((p) => {
            const min = p.minStockLevel || 0;
            const severity: StockAlert['severity'] =
              p.stockQuantity === 0 ? 'critical' : p.stockQuantity <= min / 2 ? 'high' : 'medium';
            return {
              id: p.id!,
              name: p.name,
              currentStock: p.stockQuantity,
              minStockLevel: min,
              category: p.category?.name,
              severity,
              shortage: Math.max(0, min - p.stockQuantity),
            };
          })
          .sort((a, b) => a.currentStock - b.currentStock)
      )
    );
  }

  getLowStockCount(): Observable<number> {
    return this.getLowStockProducts().pipe(map((l) => l.length));
  }
}
