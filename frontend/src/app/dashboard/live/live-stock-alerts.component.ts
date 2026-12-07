import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { LiveStreamService } from '../../core/services/live-stream.service';

export interface LowStockAlert {
  productId: number;
  sku: string;
  name: string;
  stockQuantity: number;
  minStockLevel: number;
  occurredAt?: string;
}

/**
 * US-45 : alertes de stock bas EN DIRECT (flux gRPC WatchLowStock d'inventory-service relayé en SSE).
 * Chaque produit n'apparaît qu'une fois, avec son dernier état ; les nouvelles alertes clignotent.
 */
@Component({
  selector: 'app-live-stock-alerts',
  imports: [DatePipe, RouterLink],
  template: `
    <section class="live-card">
      <header>
        <h3><span class="material-icons warn">notifications_active</span>Stock bas en direct</h3>
        <span class="live-dot" [class.on]="connected()">{{ connected() ? 'en direct' : 'connexion…' }}</span>
      </header>
      @for (a of alerts(); track a.productId) {
        <div class="row" [class.fresh]="a.productId === lastId()">
          <div>
            <strong>{{ a.name }}</strong>
            <small>{{ a.sku }}@if (a.occurredAt) { · {{ a.occurredAt | date: 'HH:mm:ss' }} }</small>
          </div>
          <span class="qty" [class.zero]="a.stockQuantity === 0">{{ a.stockQuantity }} / seuil {{ a.minStockLevel }}</span>
        </div>
      } @empty {
        <p class="empty">{{ connected() ? 'Aucun produit sous son seuil.' : 'En attente du flux…' }}</p>
      }
      @if (alerts().length) {
        <a routerLink="/purchases" class="more">Réapprovisionner ({{ alerts().length }})</a>
      }
    </section>
  `,
  styles: [`
    .live-card { background:#fff; border:1px solid #e2e8f0; border-radius:12px; padding:16px; }
    header { display:flex; justify-content:space-between; align-items:center; margin-bottom:8px; }
    h3 { margin:0; display:flex; align-items:center; gap:6px; font-size:16px; }
    .warn { color:#f59e0b; }
    .live-dot { font-size:12px; color:#64748b; display:flex; align-items:center; gap:6px; }
    .live-dot::before { content:''; width:8px; height:8px; border-radius:50%; background:#cbd5e1; }
    .live-dot.on::before { background:#16a34a; box-shadow:0 0 0 3px #dcfce7; }
    .row { display:flex; justify-content:space-between; align-items:center; gap:12px; padding:8px 6px; border-bottom:1px solid #f1f5f9; border-radius:6px; }
    .row small { display:block; color:#94a3b8; font-size:12px; }
    .row.fresh { animation: flash 2s ease; }
    .qty { font-weight:600; color:#b45309; white-space:nowrap; font-size:13px; }
    .qty.zero { color:#dc2626; }
    .empty { color:#64748b; margin:8px 0 0; }
    .more { display:inline-block; margin-top:10px; font-weight:600; color:#2563eb; text-decoration:none; }
    @keyframes flash { 0% { background:#fef3c7; } 100% { background:transparent; } }
  `],
})
export class LiveStockAlertsComponent {
  private byId = signal(new Map<number, LowStockAlert>());
  alerts = computed(() => [...this.byId().values()].sort((a, b) => a.stockQuantity - b.stockQuantity));
  lastId = signal<number | null>(null);
  connected = signal(false);

  constructor() {
    inject(LiveStreamService)
      .stream<LowStockAlert>('/products/low-stock/stream', 'low-stock', (open) => this.connected.set(open))
      .pipe(takeUntilDestroyed(inject(DestroyRef)))
      .subscribe((a) => {
        const next = new Map(this.byId());
        const known = next.has(a.productId);
        next.set(a.productId, a);
        this.byId.set(next);
        if (known || a.occurredAt) this.lastId.set(a.productId);
      });
  }
}
