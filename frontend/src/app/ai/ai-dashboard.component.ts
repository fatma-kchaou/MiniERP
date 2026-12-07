import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { AiService, AnomalyReport, Forecast, Insights, RestockResponse, RestockSuggestion } from '../core/services/ai.service';
import { AuthService } from '../core/services/auth.service';
import { ToastService } from '../core/services/toast.service';

interface ChartPoint {
  x: number;
  y: number;
  low: number;
  high: number;
  label: string;
  value: number;
}

@Component({
  selector: 'app-ai-dashboard',
  templateUrl: './ai-dashboard.component.html',
  styleUrls: ['./ai-dashboard.component.css'],
  standalone: false,
})
export class AiDashboardComponent implements OnInit {
  forecast: Forecast | null = null;
  insights: Insights | null = null;
  anomalies: AnomalyReport | null = null;
  restock: RestockResponse | null = null;
  loading = false;
  /** Message du serveur quand il n'y a pas assez d'historique (HTTP 422). */
  notEnoughData = '';
  serviceError = '';
  partialData = false;
  demoLoading = false;
  demoActive = false;

  horizon = 7;
  history = 60;
  anomalyDays = 90;
  threshold = 3.5;

  // Graphique SVG (sans bibliothèque) : largeur et hauteur du dessin
  readonly W = 640;
  readonly H = 220;
  readonly PAD = 36;
  chart: ChartPoint[] = [];
  bandPath = '';
  linePath = '';
  maxValue = 0;

  constructor(private ai: AiService, private auth: AuthService, private toast: ToastService,
              private cdr: ChangeDetectorRef) {}

  get isAdmin(): boolean {
    return this.auth.hasRole('ADMIN');
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.cdr.markForCheck();
    this.notEnoughData = '';
    this.serviceError = '';
    const from = new Date();
    from.setDate(from.getDate() - this.anomalyDays);
    let forecastError: any = null;
    let insightsError: any = null;
    let anomaliesError: any = null;
    let restockError: any = null;
    forkJoin({
      forecast: this.ai.forecast(this.horizon, this.history).pipe(catchError(err => { forecastError = err; return of(null); })),
      insights: this.ai.insights(30).pipe(catchError(err => { insightsError = err; return of(null); })),
      anomalies: this.ai.anomalies(this.iso(from), undefined, this.threshold).pipe(catchError(err => { anomaliesError = err; return of(null); })),
      restock: this.ai.restock(Math.min(this.history, 90), this.horizon).pipe(catchError(err => { restockError = err; return of(null); })),
    }).subscribe({
      next: ({ forecast, insights, anomalies, restock }) => {
        this.forecast = forecast;
        this.insights = insights;
        this.anomalies = anomalies;
        this.restock = restock;
        const errors = [forecastError, insightsError, anomaliesError, restockError].filter(Boolean);
        this.partialData = errors.length > 0 && errors.length < 4;
        if (forecastError?.status === 422) this.notEnoughData = forecastError.error?.message || 'Historique insuffisant pour calculer une prévision.';
        if (errors.length === 4) this.serviceError = 'Le service Predictive Intelligence est indisponible.';
        this.buildChart();
        this.loading = false;
        this.cdr.detectChanges();
      },
    });
  }

  createDemo(): void {
    this.demoLoading = true;
    this.ai.createDemoData(90).subscribe({
      next: (r) => {
        this.demoLoading = false;
        this.demoActive = true;
        this.toast.success(`${r.sales} ventes de démonstration créées sur ${r.days} jours`);
        this.load();
      },
      error: (err) => { this.demoLoading = false; this.toast.error(err.error?.message || 'Création impossible'); },
    });
  }

  clearDemo(): void {
    if (!confirm('Supprimer les ventes de démonstration (factures DEMO-…) ? Les vraies ventes sont conservées.')) {
      return;
    }
    this.ai.clearDemoData().subscribe({
      next: (r) => {
        this.demoActive = false;
        this.toast.success(`${r.sales} ventes de démonstration supprimées`);
        this.load();
      },
      error: (err) => this.toast.error(err.error?.message || 'Suppression impossible'),
    });
  }

  get anomalyCount(): number | null { return this.anomalies ? this.anomalies.anomalousDays.length + this.anomalies.anomalousSales.length : null; }
  get riskCount(): number | null { return this.restock ? this.restock.suggestions.filter(s => s.daysLeft !== null && s.daysLeft <= this.restock!.coverDays).length : null; }
  get demandRanking(): RestockSuggestion[] { return [...(this.restock?.suggestions || [])].sort((a,b) => Number(b.dailyVelocity)-Number(a.dailyVelocity)).slice(0,5); }

  factors(): { day: string; value: number }[] {
    return Object.entries(this.forecast?.weeklyFactors || {}).map(([day, value]) => ({ day, value }));
  }

  maxFactor(): number {
    return Math.max(1, ...this.factors().map((f) => f.value));
  }

  /** Courbe de prévision + zone de l'intervalle de confiance à 95 %. */
  private buildChart(): void {
    const pts = this.forecast?.points || [];
    if (!pts.length) {
      this.chart = [];
      return;
    }
    this.maxValue = Math.max(...pts.map((p) => Number(p.upperTtc))) * 1.1 || 1;
    const innerW = this.W - 2 * this.PAD;
    const innerH = this.H - 2 * this.PAD;
    const sx = (i: number) => this.PAD + (pts.length === 1 ? innerW / 2 : (i * innerW) / (pts.length - 1));
    const sy = (v: number) => this.PAD + innerH - (v / this.maxValue) * innerH;
    this.chart = pts.map((p, i) => ({
      x: sx(i),
      y: sy(Number(p.predictedTtc)),
      low: sy(Number(p.lowerTtc)),
      high: sy(Number(p.upperTtc)),
      label: `${p.dayOfWeek.substring(0, 3)} ${p.date.substring(8, 10)}/${p.date.substring(5, 7)}`,
      value: Number(p.predictedTtc),
    }));
    this.linePath = this.chart.map((c, i) => `${i ? 'L' : 'M'}${c.x},${c.y}`).join(' ');
    const top = this.chart.map((c, i) => `${i ? 'L' : 'M'}${c.x},${c.high}`).join(' ');
    const bottom = [...this.chart].reverse().map((c) => `L${c.x},${c.low}`).join(' ');
    this.bandPath = `${top} ${bottom} Z`;
  }

  gridLines(): { y: number; label: string }[] {
    const innerH = this.H - 2 * this.PAD;
    return [0, 0.25, 0.5, 0.75, 1].map((r) => ({
      y: this.PAD + innerH - r * innerH,
      label: Math.round(r * this.maxValue).toLocaleString('fr-FR'),
    }));
  }

  private iso(d: Date): string {
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  }
}
