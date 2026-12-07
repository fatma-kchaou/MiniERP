import { ChangeDetectorRef, Component, DestroyRef, HostListener, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Product, ProductService, StockAlert } from '../core/services/product.service';
import { AuthService } from '../core/services/auth.service';
import { AnalyticsService, SalesReport } from '../core/services/analytics.service';
import { SaleService, SaleView } from '../core/services/sale.service';
import { LiveStreamService } from '../core/services/live-stream.service';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

type LoadState = 'loading' | 'ready' | 'error';
interface DailyUpdate { salesCount: number; revenueTtc: number; }
interface StockUpdate { productId: number; sku: string; name: string; stockQuantity: number; minStockLevel: number; }
interface RestockSuggestion { productId: number; name: string; stockQuantity: number; dailyVelocity: number; daysLeft: number | null; suggestedQuantity: number; }
interface RestockSummary { suggestions: RestockSuggestion[]; coverDays: number; method: string; }

@Component({
  selector: 'app-dashboard',
  templateUrl: './dashboard.component.html',
  styleUrls: ['./dashboard.component.css'],
  standalone: false,
})
export class Dashboard implements OnInit {
  stockAlerts: StockAlert[] = [];
  products: Product[] = [];
  lowStockCount: number | null = null;
  today: SalesReport | null = null;
  month: SalesReport | null = null;
  previousMonth: SalesReport | null = null;
  recentSales: SaleView[] = [];
  restock: RestockSummary | null = null;
  restockHorizon = 14;
  liveRevenueTtc: number | null = null;
  liveSalesCount: number | null = null;
  liveSalesConnected: boolean | null = null;
  liveStockConnected: boolean | null = null;
  salesState: LoadState = 'loading';
  stockState: LoadState = 'loading';
  recentState: LoadState = 'loading';
  restockState: LoadState = 'loading';
  isManager = false;
  selectedPeriod = `${new Date().getFullYear()}-${String(new Date().getMonth() + 1).padStart(2, '0')}`;
  periodMenuOpen = false;
  readonly periodOptions = Array.from({ length: 12 }, (_, index) => {
    const date = new Date(new Date().getFullYear(), new Date().getMonth() - index, 1);
    return { value: `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`, label: new Intl.DateTimeFormat('fr-FR', { month: 'long', year: 'numeric' }).format(date) };
  });

  get selectedPeriodLabel(): string {
    return this.periodOptions.find((period) => period.value === this.selectedPeriod)?.label || 'Période';
  }

  togglePeriodMenu(event: Event): void {
    event.stopPropagation();
    this.periodMenuOpen = !this.periodMenuOpen;
  }

  selectPeriod(value: string): void {
    this.selectedPeriod = value;
    this.periodMenuOpen = false;
    this.loadSalesData();
  }

  onPeriodKeydown(event: KeyboardEvent): void {
    const current = Math.max(0, this.periodOptions.findIndex((period) => period.value === this.selectedPeriod));
    if (event.key === 'Escape') { this.periodMenuOpen = false; return; }
    if (event.key === 'Enter' || event.key === ' ') { event.preventDefault(); this.periodMenuOpen = !this.periodMenuOpen; return; }
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      const delta = event.key === 'ArrowDown' ? 1 : -1;
      const next = (current + delta + this.periodOptions.length) % this.periodOptions.length;
      this.selectPeriod(this.periodOptions[next].value);
      this.periodMenuOpen = true;
    }
  }

  @HostListener('document:click')
  closePeriodMenu(): void { this.periodMenuOpen = false; }

  constructor(
    private router: Router,
    private productService: ProductService,
    private authService: AuthService,
    private analytics: AnalyticsService,
    private sales: SaleService,
    private liveStreams: LiveStreamService,
    private http: HttpClient,
    private cdr: ChangeDetectorRef,
    private destroyRef: DestroyRef
  ) {}

  ngOnInit(): void {
    this.isManager = this.authService.isManager();
    if (!this.authService.isLoggedIn()) return;
    this.loadStockAlerts();
    this.loadSalesData();
    if (this.isManager) this.loadRestock(14);
    this.connectLiveStreams();
  }

  loadSalesData(): void {
    const [year, month] = this.selectedPeriod.split('-').map(Number);
    const selected = new Date(year, month - 1, 1);
    const previous = new Date(year, month - 2, 1);
    this.salesState = 'loading';
    this.analytics.getDailyReport().subscribe({ next: (r) => { this.today = r; this.cdr.detectChanges(); }, error: () => this.cdr.detectChanges() });
    this.analytics.getMonthlyReport(selected.getFullYear(), selected.getMonth() + 1).subscribe({
      next: (r) => { this.month = r; this.salesState = 'ready'; this.cdr.detectChanges(); },
      error: () => { this.month = null; this.salesState = 'error'; this.cdr.detectChanges(); },
    });
    this.analytics.getMonthlyReport(previous.getFullYear(), previous.getMonth() + 1).subscribe({
      next: (r) => { this.previousMonth = r; this.cdr.detectChanges(); }, error: () => { this.previousMonth = null; this.cdr.detectChanges(); },
    });
    this.recentState = 'loading';
    this.sales.getAllSales().subscribe({
      next: (list) => {
        this.recentSales = list.filter((s) => s.status !== 'ANNULEE').sort((a, b) => +new Date(b.saleDate) - +new Date(a.saleDate)).slice(0, 4);
        this.recentState = 'ready'; this.cdr.detectChanges();
      },
      error: () => { this.recentSales = []; this.recentState = 'error'; this.cdr.detectChanges(); },
    });
  }

  loadStockAlerts(): void {
    this.stockState = 'loading';
    this.productService.getStockAlerts().subscribe({
      next: (alerts) => { this.stockAlerts = alerts.slice(0, 4); this.lowStockCount = alerts.length; this.stockState = 'ready'; this.cdr.detectChanges(); },
      error: () => { this.stockAlerts = []; this.lowStockCount = null; this.stockState = 'error'; this.cdr.detectChanges(); },
    });
    this.productService.getAllProducts().subscribe({
      next: (products) => { this.products = products; this.cdr.detectChanges(); },
      error: () => { this.products = []; this.cdr.detectChanges(); },
    });
  }

  loadRestock(days: number): void {
    this.restockHorizon = days;
    this.restockState = 'loading';
    this.restock = null;
    this.http.get<RestockSummary>(`${environment.apiUrl}/analytics/ai/restock`, { params: { coverDays: days } }).subscribe({
      next: (r) => { this.restock = r; this.restockState = 'ready'; this.cdr.detectChanges(); },
      error: () => { this.restockState = 'error'; this.cdr.detectChanges(); },
    });
  }

  private connectLiveStreams(): void {
    if (this.isManager) {
      this.liveStreams.stream<DailyUpdate>('/analytics/daily/stream', 'daily', (open) => {
        this.liveSalesConnected = open; this.cdr.detectChanges();
      }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe((update) => {
        this.liveRevenueTtc = update.revenueTtc;
        this.liveSalesCount = update.salesCount;
        this.cdr.detectChanges();
      });
    }
    this.liveStreams.stream<StockUpdate>('/products/low-stock/stream', 'low-stock', (open) => {
      this.liveStockConnected = open; this.cdr.detectChanges();
    }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe((update) => {
      const alert: StockAlert = {
        id: update.productId, name: update.name, currentStock: update.stockQuantity,
        minStockLevel: update.minStockLevel, severity: update.stockQuantity === 0 ? 'critical' : update.stockQuantity <= update.minStockLevel / 2 ? 'high' : 'medium',
        shortage: Math.max(0, update.minStockLevel - update.stockQuantity),
      };
      const next = [alert, ...this.stockAlerts.filter((a) => a.id !== alert.id)].sort((a, b) => a.currentStock - b.currentStock);
      this.stockAlerts = next.slice(0, 4);
      this.lowStockCount = Math.max(this.lowStockCount ?? 0, next.length);
      this.stockState = 'ready';
      this.cdr.detectChanges();
    });
  }

  get revenueDelta(): number | null {
    if (!this.month || !this.previousMonth || !this.previousMonth.totalRevenue) return null;
    return ((this.month.totalRevenue - this.previousMonth.totalRevenue) / this.previousMonth.totalRevenue) * 100;
  }

  get salesDelta(): number | null {
    if (!this.month || !this.previousMonth || !this.previousMonth.totalSales) return null;
    return ((this.month.totalSales - this.previousMonth.totalSales) / this.previousMonth.totalSales) * 100;
  }

  get normalStockCount(): number { return this.products.filter((p) => p.stockQuantity > (p.minStockLevel || 0)).length; }
  get outOfStockCount(): number { return this.products.filter((p) => p.stockQuantity === 0).length; }
  get activeProductCount(): number | null { return this.products.length || null; }
  get watchedStockCount(): number { return (this.lowStockCount || 0) + this.outOfStockCount; }

  productCategory(productId: number): string {
    return this.products.find((p) => p.id === productId)?.category?.name || 'Produit';
  }

  productBar(quantity: number): number {
    const max = Math.max(...(this.month?.topProducts || []).map((p) => p.quantitySold), 1);
    return Math.max(8, Math.round((quantity / max) * 100));
  }

  get chartPoints(): string {
    const values = this.cumulativeValues(this.month?.dailySales.map((d) => d.revenue) || []);
    return this.toPoints(values);
  }

  get previousChartPoints(): string {
    const values = this.cumulativeValues(this.previousMonth?.dailySales.map((d) => d.revenue) || []);
    return this.toPoints(values);
  }

  private cumulativeValues(values: number[]): number[] {
    let total = 0;
    return values.map((value) => (total += value));
  }

  private toPoints(values: number[]): string {
    if (!values.length) return '';
    const max = Math.max(...values, ...(this.cumulativeValues(this.previousMonth?.dailySales.map((d) => d.revenue) || [])), 1);
    return values.map((value, index) => `${20 + (index * 560) / Math.max(values.length - 1, 1)},${180 - (value / max) * 150}`).join(' ');
  }

  get chartDays() {
    const days = this.month?.dailySales || [];
    const step = Math.max(1, Math.ceil(days.length / 12));
    return days.filter((_, index) => index % step === 0 || index === days.length - 1);
  }

  chartHeight(value: number): number {
    const max = Math.max(...(this.month?.dailySales || []).map((d) => d.revenue), 1);
    return Math.max(value ? 8 : 2, Math.round((value / max) * 100));
  }

  viewAllAlerts(): void { this.router.navigate(['/inventory']); }
}
