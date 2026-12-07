import { Injectable, computed, signal } from '@angular/core';
import { CartLine, ShopProduct } from './shop.models';

const KEY = 'shop.cart';
const STAMP_DUTY = 1; // timbre fiscal (DT), ajouté une fois par commande, comme côté serveur

/** Panier conservé dans le navigateur (localStorage) : il survit au rechargement de la page. */
@Injectable({ providedIn: 'root' })
export class CartService {
  readonly lines = signal<CartLine[]>(this.load());
  readonly count = computed(() => this.lines().reduce((n, l) => n + l.quantity, 0));
  readonly totalTtc = computed(() => round(this.lines().reduce((t, l) => t + l.priceTtc * l.quantity, 0)));
  readonly totalHt = computed(() => round(this.lines().reduce((t, l) => t + l.priceHt * l.quantity, 0)));
  readonly stampDuty = computed(() => (this.lines().length ? STAMP_DUTY : 0));
  readonly grandTotal = computed(() => round(this.totalTtc() + this.stampDuty()));

  add(p: ShopProduct, quantity = 1): void {
    const lines = [...this.lines()];
    const existing = lines.find((l) => l.productId === p.id);
    if (existing) {
      existing.quantity = Math.min(99, existing.quantity + quantity);
    } else {
      lines.push({
        productId: p.id, name: p.name, priceTtc: p.priceTtc, priceHt: p.priceHt,
        imageUrl: p.imageUrl, categoryName: p.categoryName, quantity: Math.min(99, quantity),
      });
    }
    this.save(lines);
  }

  setQuantity(productId: number, quantity: number): void {
    if (quantity < 1) return this.remove(productId);
    this.save(this.lines().map((l) => (l.productId === productId ? { ...l, quantity: Math.min(99, quantity) } : l)));
  }

  remove(productId: number): void {
    this.save(this.lines().filter((l) => l.productId !== productId));
  }

  clear(): void {
    this.save([]);
  }

  private save(lines: CartLine[]): void {
    this.lines.set(lines);
    try {
      localStorage.setItem(KEY, JSON.stringify(lines));
    } catch {
      /* stockage indisponible (navigation privée) : le panier reste en mémoire */
    }
  }

  private load(): CartLine[] {
    try {
      const raw = localStorage.getItem(KEY);
      const parsed = raw ? JSON.parse(raw) : [];
      return Array.isArray(parsed) ? parsed.filter((l) => l && l.productId && l.quantity > 0) : [];
    } catch {
      return [];
    }
  }
}

function round(n: number): number {
  return Math.round(n * 1000) / 1000;
}
