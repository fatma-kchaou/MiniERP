import { Component, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';

interface Suggestion {
  productId: number; name: string; stockQuantity: number; minStockLevel: number;
  dailyVelocity: number; daysLeft: number | null; stockoutDate: string | null; suggestedQuantity: number;
}
interface RestockResponse { historyDays: number; coverDays: number; suggestions: Suggestion[]; method: string; }

/**
 * US-75 : réapprovisionnement suggéré par analytics-service
 * (vitesse de vente par produit × jours à couvrir + seuil − stock lu dans inventory par gRPC).
 */
@Component({
  selector: 'app-restock-suggestions',
  imports: [DecimalPipe, DatePipe, RouterLink],
  template: `
    <section class="live-card">
      <header>
        <h3><span class="material-icons ai">auto_awesome</span>Réapprovisionnement suggéré</h3>
        <label>Couvrir
          <select [value]="cover()" (change)="load(+$any($event.target).value)">
            <option value="7">7 jours</option><option value="14">14 jours</option><option value="30">30 jours</option>
          </select>
        </label>
      </header>
      @if (error()) {
        <p class="empty">{{ error() }}</p>
      } @else if (data(); as d) {
        @for (s of d.suggestions; track s.productId) {
          <div class="row">
            <div>
              <strong>{{ s.name }}</strong>
              <small>{{ s.dailyVelocity | number: '1.1-2' }} vendus/jour · stock {{ s.stockQuantity }}
                @if (s.stockoutDate) { · rupture vers le {{ s.stockoutDate | date: 'dd/MM' }} }</small>
            </div>
            <span class="qty">+{{ s.suggestedQuantity }}</span>
          </div>
        } @empty {
          <p class="empty">Aucun réapprovisionnement nécessaire pour {{ d.coverDays }} jours.</p>
        }
        <p class="method">{{ d.method }}</p>
        @if (d.suggestions.length) { <a routerLink="/purchases" class="more">Créer un bon de commande</a> }
      } @else {
        <p class="empty">Calcul en cours…</p>
      }
    </section>
  `,
  styles: [`
    .live-card { background:#fff; border:1px solid #e2e8f0; border-radius:12px; padding:16px; }
    header { display:flex; justify-content:space-between; align-items:center; margin-bottom:8px; gap:8px; }
    h3 { margin:0; display:flex; align-items:center; gap:6px; font-size:16px; }
    .ai { color:#7c3aed; }
    label { font-size:12px; color:#64748b; display:flex; gap:6px; align-items:center; text-transform:none; }
    select { padding:4px 6px; border:1px solid #e2e8f0; border-radius:6px; width:auto; }
    .row { display:flex; justify-content:space-between; align-items:center; gap:12px; padding:8px 0; border-bottom:1px solid #f1f5f9; }
    .row small { display:block; color:#94a3b8; font-size:12px; }
    .qty { font-weight:700; color:#7c3aed; font-size:15px; }
    .empty { color:#64748b; margin:8px 0 0; }
    .method { color:#94a3b8; font-size:11px; margin:10px 0 0; }
    .more { display:inline-block; margin-top:8px; font-weight:600; color:#2563eb; text-decoration:none; }
  `],
})
export class RestockSuggestionsComponent {
  private http = inject(HttpClient);
  data = signal<RestockResponse | null>(null);
  error = signal('');
  cover = signal(14);

  constructor() {
    this.load(14);
  }

  load(coverDays: number): void {
    this.cover.set(coverDays);
    this.data.set(null);
    this.error.set('');
    this.http.get<RestockResponse>(`${environment.apiUrl}/analytics/ai/restock`, { params: { coverDays } }).subscribe({
      next: (d) => this.data.set(d),
      error: (e) => this.error.set(e?.error?.message || 'Suggestions indisponibles pour le moment'),
    });
  }
}
