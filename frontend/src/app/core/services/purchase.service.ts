import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface PurchaseItem {
  productId: number;
  productName?: string;
  quantity: number;
  unitCost: number;
  lineTotal?: number;
}

export type PurchaseStatus = 'COMMANDEE' | 'RECUE' | 'ANNULEE';

export interface Purchase {
  id?: number;
  orderNumber?: string;
  supplierId?: number;
  supplier?: { id: number; name: string };
  createdBy?: string;
  purchaseDate?: string;
  receivedDate?: string;
  totalAmount?: number;
  status?: PurchaseStatus | string;
  items?: PurchaseItem[];
}

/** JSON renvoyé par purchase-service (PurchaseResponse). */
interface PurchaseResponse {
  id: number;
  orderNumber: string;
  supplierId: number;
  supplierName: string;
  createdBy: string;
  orderDate: string;
  receivedDate?: string;
  status: PurchaseStatus;
  totalAmount: number;
  items: PurchaseItem[];
}

@Injectable({
  providedIn: 'root',
})
export class PurchaseService {
  private apiUrl = `${environment.apiUrl}/purchases`;

  constructor(private http: HttpClient) {}

  private static toPurchase(p: PurchaseResponse): Purchase {
    return {
      id: p.id,
      orderNumber: p.orderNumber,
      supplierId: p.supplierId,
      supplier: { id: p.supplierId, name: p.supplierName },
      createdBy: p.createdBy,
      purchaseDate: p.orderDate,
      receivedDate: p.receivedDate,
      totalAmount: Number(p.totalAmount),
      status: p.status,
      items: p.items,
    };
  }

  /** Le filtre par statut est fait par le serveur ; fournisseur et dates sont filtrés ici. */
  getAllPurchases(status?: string, supplierId?: number, from?: string, to?: string): Observable<Purchase[]> {
    let params = new HttpParams();
    if (status) params = params.set('status', status);
    return this.http.get<PurchaseResponse[]>(this.apiUrl, { params }).pipe(
      map((l) => l.map(PurchaseService.toPurchase)),
      map((l) =>
        l.filter((p) => {
          const day = (p.purchaseDate || '').substring(0, 10);
          return (!supplierId || p.supplierId === Number(supplierId))
            && (!from || day >= from) && (!to || day <= to);
        })
      )
    );
  }

  getPurchaseById(id: number): Observable<Purchase> {
    return this.http.get<PurchaseResponse>(`${this.apiUrl}/${id}`).pipe(map(PurchaseService.toPurchase));
  }

  createPurchase(purchase: { supplierId: number; items: PurchaseItem[] }): Observable<Purchase> {
    const body = {
      supplierId: Number(purchase.supplierId),
      items: purchase.items.map((i) => ({
        productId: Number(i.productId),
        productName: i.productName,
        quantity: Number(i.quantity),
        unitCost: Number(i.unitCost),
      })),
    };
    return this.http.post<PurchaseResponse>(this.apiUrl, body).pipe(map(PurchaseService.toPurchase));
  }

  /** Réception : purchase-service ajoute le stock par gRPC AddStock, puis passe la commande à RECUE. */
  completePurchase(id: number): Observable<Purchase> {
    return this.http.patch<PurchaseResponse>(`${this.apiUrl}/${id}/receive`, {}).pipe(map(PurchaseService.toPurchase));
  }

  cancelPurchase(id: number): Observable<Purchase> {
    return this.http.patch<PurchaseResponse>(`${this.apiUrl}/${id}/cancel`, {}).pipe(map(PurchaseService.toPurchase));
  }
}
