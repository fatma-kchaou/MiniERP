/** Modèles de la boutique en ligne (réponses de /api/v1/catalog et /api/v1/orders via la gateway). */

export interface ShopProduct {
  id: number;
  name: string;
  description?: string;
  priceHt: number;
  priceTtc: number;
  categoryId?: number;
  categoryName?: string;
  imageUrl?: string;
  available: boolean;
  fewLeft: boolean;
}

export interface ShopCategory {
  id: number;
  name: string;
  description?: string;
  productCount: number;
}

export interface ShopPage {
  items: ShopProduct[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface CartLine {
  productId: number;
  name: string;
  priceTtc: number;
  priceHt: number;
  imageUrl?: string;
  categoryName?: string;
  quantity: number;
}

export interface OrderRequest {
  fullName: string;
  phone: string;
  address: string;
  items: { productId: number; quantity: number }[];
}

export interface OrderLine {
  productId: number;
  productName: string;
  quantity: number;
  unitPriceHt: number;
  lineHt: number;
}

export interface Order {
  id: number;
  orderNumber: string;
  orderDate: string;
  status: 'CONFIRMEE' | 'ANNULEE';
  totalHt: number;
  totalTva: number;
  stampDuty: number;
  totalTtc: number;
  items: OrderLine[];
  deliveryName: string;
  phone: string;
  address: string;
  fiscalStatus?: 'DECLAREE' | 'REJETEE' | 'EN_ATTENTE_DECLARATION';
  declarationNumber?: string;
}

/** Message lisible à partir d'une erreur de l'API (format { message } de @RestControllerAdvice / gateway). */
export function apiMessage(err: any, fallback = 'Une erreur est survenue'): string {
  if (err?.status === 0) return 'Serveur injoignable : vérifiez que la gateway (port 8090) est démarrée.';
  return err?.error?.message || fallback;
}
