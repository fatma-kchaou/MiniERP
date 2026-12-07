import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { LiveStreamService } from '../../core/services/live-stream.service';
import { environment } from '../../../environments/environment';

interface DailyUpdate { date: string; salesCount: number; revenueTtc: number; at: string; }
interface VatReport { from: string; to: string; salesCount: number; revenueHt: number; vatCollected: number; revenueTtc: number; }

/**
 * US-46 : chiffre d'affaires du jour EN DIRECT (flux gRPC StreamDailySales relayé en SSE) + rapport TVA.
 * La courbe ajoute un point à chaque vente enregistrée (caisse ou boutique en ligne).
 */
@Component({
  selector: 'app-live-sales',
  imports: [DecimalPipe, DatePipe],
  template: `
    <section class="live-card">
      <header>
        <h3><span class="material-icons ok">show_chart</span>Chiffre d'affaires du jour</h3>
        <span class="live-dot" [class.on]="connected()">{{ connected() ? 'en direct' : 'connexion…' }}</span>
      </header>
      <div class="kpi">
        <strong>{{ current()?.revenueTtc ?? 0 | number: '1.3-3' }} <small>DT TTC</small></strong>
        <span>{{ current()?.salesCount ?? 0 }} vente(s)@if (current()) { · mis à jour à {{ current()!.at | date: 'HH:mm:ss' }} }</span>
      </div>
      <svg viewBox="0 0 300 90" preserveAspectRatio="none" role="img" aria-label="Évolution du chiffre d'affaires du jour">
        <polyline class="area" [attr.points]="area()" />
        <polyline class="line" [attr.points]="line()" />
        @for (p of dots(); track $index) { <circle [attr.cx]="p[0]" [attr.cy]="p[1]" r="2.5" /> }
      </svg>
      <div class="vat">
        @for (r of reports(); track r.label) {
          <div>
            <span>{{ r.label }}</span>
            <strong>{{ r.data?.revenueHt ?? 0 | number: '1.3-3' }} HT</strong>
            <small>TVA collectée {{ r.data?.vatCollected ?? 0 | number: '1.3-3' }} · {{ r.data?.salesCount ?? 0 }} vente(s)</small>
          </div>
        }
      </div>
    </section>
  `,
  styles: [`
    .live-card { background:#fff; border:1px solid #e2e8f0; border-radius:12px; padding:16px; }
    header { display:flex; justify-content:space-between; align-items:center; }
    h3 { margin:0; display:flex; align-items:center; gap:6px; font-size:16px; }
    .ok { color:#2563eb; }
    .live-dot { font-size:12px; color:#64748b; display:flex; align-items:center; gap:6px; }
    .live-dot::before { content:''; width:8px; height:8px; border-radius:50%; background:#cbd5e1; }
    .live-dot.on::before { background:#16a34a; box-shadow:0 0 0 3px #dcfce7; }
    .kpi { margin:12px 0 4px; display:flex; flex-direction:column; }
    .kpi strong { font-size:26px; } .kpi small { font-size:13px; color:#64748b; font-weight:500; }
    .kpi span { color:#64748b; font-size:13px; }
    svg { width:100%; height:90px; display:block; }
    .line { fill:none; stroke:#2563eb; stroke-width:2; vector-effect:non-scaling-stroke; }
    .area { fill:#dbeafe; stroke:none; opacity:.7; }
    circle { fill:#2563eb; }
    .vat { display:grid; grid-template-columns:1fr 1fr; gap:10px; margin-top:12px; }
    .vat div { background:#f8fafc; border-radius:8px; padding:10px; display:flex; flex-direction:column; gap:2px; }
    .vat span { font-size:12px; color:#64748b; text-transform:uppercase; letter-spacing:.5px; }
    .vat small { color:#64748b; font-size:12px; }
  `],
})
export class LiveSalesComponent {
  private http = inject(HttpClient);
  points = signal<DailyUpdate[]>([]);
  connected = signal(false);
  current = computed(() => this.points().at(-1) ?? null);
  private today = signal<VatReport | null>(null);
  private month = signal<VatReport | null>(null);
  reports = computed(() => [
    { label: "Aujourd'hui", data: this.today() },
    { label: 'Ce mois-ci', data: this.month() },
  ]);

  private coords = computed<[number, number][]>(() => {
    const pts = this.points();
    if (!pts.length) return [];
    const max = Math.max(...pts.map((p) => p.revenueTtc), 1);
    const step = pts.length > 1 ? 300 / (pts.length - 1) : 0;
    return pts.map((p, i) => [pts.length > 1 ? i * step : 150, 85 - (p.revenueTtc / max) * 75]);
  });
  line = computed(() => this.coords().map(([x, y]) => `${x},${y}`).join(' '));
  area = computed(() => {
    const c = this.coords();
    return c.length ? `${c[0][0]},90 ${this.line()} ${c[c.length - 1][0]},90` : '';
  });
  dots = computed(() => this.coords());

  constructor() {
    inject(LiveStreamService)
      .stream<DailyUpdate>('/analytics/daily/stream', 'daily', (open) => this.connected.set(open))
      .pipe(takeUntilDestroyed(inject(DestroyRef)))
      .subscribe((u) => {
        this.points.set([...this.points(), u].slice(-60));
        this.loadReports();   // le rapport TVA suit les nouvelles ventes
      });
    this.loadReports();
  }

  private loadReports(): void {
    const now = new Date();
    const iso = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    const base = `${environment.apiUrl}/analytics/report`;
    this.http.get<VatReport>(base).subscribe({ next: (r) => this.today.set(r), error: () => {} });
    this.http.get<VatReport>(base, { params: { from: iso(new Date(now.getFullYear(), now.getMonth(), 1)), to: iso(now) } })
      .subscribe({ next: (r) => this.month.set(r), error: () => {} });
  }
}
