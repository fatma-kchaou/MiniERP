import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../environments/environment';

/** Ligne envoyée à POST /api/v1/sales : le prix et le nom viennent du catalogue (gRPC GetProduct). */
export interface SaleItemInput {
  productId: number;
  quantity: number;
}

export interface SaleDTO {
  clientId: number;
  items: SaleItemInput[];
}

export type FiscalStatus = 'DECLAREE' | 'REJETEE' | 'EN_ATTENTE_DECLARATION';

export interface SaleItemView {
  quantity: number;
  unitPrice: number;
  subTotal: number;      // HT de la ligne
  vatRate: number;       // 0.19
  vatAmount: number;
  totalTtc: number;
  product: { id: number; name: string };
}

export interface SaleView {
  id: number;
  invoiceNumber?: string;
  saleDate: string;
  status: 'VALIDEE' | 'ANNULEE' | string;
  totalAmount: number;   // = totalTtc (ancien nom)
  totalHt: number;
  totalTva: number;
  stampDuty: number;
  totalTtc: number;
  client?: { id: number; name: string };
  user?: { username: string };
  items: SaleItemView[];
  // Suivi 2 : déclaration SOAP à la plateforme e-facture
  fiscalStatus?: FiscalStatus;
  declarationNumber?: string;
  fiscalMessage?: string;
}

/** JSON renvoyé par sales-service (SaleResponse). */
interface SaleResponse {
  id: number;
  invoiceNumber: string;
  clientId: number;
  clientName: string;
  cashierEmail: string;
  saleDate: string;
  status: string;
  totalHt: number;
  totalTva: number;
  stampDuty: number;
  totalTtc: number;
  items: { productId: number; productName: string; quantity: number; unitPrice: number; lineHt: number }[];
  fiscalStatus?: FiscalStatus;
  declarationNumber?: string;
  fiscalMessage?: string;
}

@Injectable({
  providedIn: 'root',
})
export class SaleService {
  private apiUrl = `${environment.apiUrl}/sales`;

  constructor(private http: HttpClient) {}

  private static toView(s: SaleResponse): SaleView {
    const ht = Number(s.totalHt) || 0;
    const rate = ht > 0 ? Number(s.totalTva) / ht : 0.19;   // taux appliqué par le serveur (19 %)
    return {
      id: s.id,
      invoiceNumber: s.invoiceNumber,
      saleDate: s.saleDate,
      status: s.status,
      totalAmount: Number(s.totalTtc),
      totalHt: ht,
      totalTva: Number(s.totalTva),
      stampDuty: Number(s.stampDuty),
      totalTtc: Number(s.totalTtc),
      client: { id: s.clientId, name: s.clientName },
      user: { username: s.cashierEmail },
      items: (s.items || []).map((i) => {
        const lineHt = Number(i.lineHt);
        const vat = lineHt * rate;
        return {
          quantity: i.quantity,
          unitPrice: Number(i.unitPrice),
          subTotal: lineHt,
          vatRate: rate,
          vatAmount: vat,
          totalTtc: lineHt + vat,
          product: { id: i.productId, name: i.productName },
        };
      }),
      fiscalStatus: s.fiscalStatus,
      declarationNumber: s.declarationNumber,
      fiscalMessage: s.fiscalMessage,
    };
  }

  /**
   * Une vente déclenche côté serveur : gRPC GetProduct + ReserveStock (inventory),
   * gRPC RecordSale (analytics) et SOAP DeclarerFacture (einvoice).
   */
  createSale(sale: SaleDTO): Observable<SaleView> {
    return this.http.post<SaleResponse>(this.apiUrl, sale).pipe(map(SaleService.toView));
  }

  getAllSales(clientId?: number): Observable<SaleView[]> {
    let params = new HttpParams();
    if (clientId) params = params.set('clientId', clientId);
    return this.http.get<SaleResponse[]>(this.apiUrl, { params }).pipe(map((l) => l.map(SaleService.toView)));
  }

  getSaleById(id: number): Observable<SaleView> {
    return this.http.get<SaleResponse>(`${this.apiUrl}/${id}`).pipe(map(SaleService.toView));
  }

  /** Annulation : le stock est remis par gRPC AddStock. */
  cancelSale(id: number): Observable<SaleView> {
    return this.http.patch<SaleResponse>(`${this.apiUrl}/${id}/cancel`, {}).pipe(map(SaleService.toView));
  }

  /** Relance la déclaration SOAP d'une facture REJETEE ou EN_ATTENTE_DECLARATION. */
  declareSale(id: number): Observable<SaleView> {
    return this.http.patch<SaleResponse>(`${this.apiUrl}/${id}/declare`, {}).pipe(map(SaleService.toView));
  }
}
