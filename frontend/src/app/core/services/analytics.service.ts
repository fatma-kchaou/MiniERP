import { Injectable } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { SaleService, SaleView } from './sale.service';
import { ProductService, Product } from './product.service';

export interface SalesReport {
  totalRevenue: number;
  totalHt: number;
  totalTva: number;
  totalProfit: number;
  totalSales: number;
  totalItems: number;
  averageOrderValue: number;
  topProducts: ProductSales[];
  vatBreakdown: VatReport[];
  dailySales: DailySales[];
}

export interface ProductSales {
  productId: number;
  productName: string;
  quantitySold: number;
  totalRevenue: number;
  totalProfit: number;
  profitMargin: number;
}

export interface VatReport {
  vatRate: number;
  baseAmount: number;
  vatAmount: number;
  totalAmount: number;
  transactionCount: number;
}

export interface DailySales {
  date: string;
  revenue: number;
  profit?: number;
  salesCount: number;
}

/**
 * Rapports de ventes calculés dans le navigateur à partir de GET /sales (sales-service)
 * et du prix d'achat des produits (inventory-service). Les ventes ANNULEE sont exclues.
 * (analytics-service expose ses totaux en gRPC GetSalesReport, et sa partie IA en REST : voir AiService.)
 */
@Injectable({
  providedIn: 'root',
})
export class AnalyticsService {
  constructor(private sales: SaleService, private products: ProductService) {}

  getDailyReport(date?: string): Observable<SalesReport> {
    const d = date || AnalyticsService.iso(new Date());
    return this.build(d, d);
  }

  getWeeklyReport(endDate?: string): Observable<SalesReport> {
    const end = endDate ? new Date(endDate) : new Date();
    const start = new Date(end);
    start.setDate(end.getDate() - 6);
    return this.build(AnalyticsService.iso(start), AnalyticsService.iso(end));
  }

  getMonthlyReport(year?: number, month?: number): Observable<SalesReport> {
    const now = new Date();
    const y = Number(year || now.getFullYear());
    const m = Number(month || now.getMonth() + 1);
    const last = new Date(y, m, 0).getDate();
    const mm = String(m).padStart(2, '0');
    return this.build(`${y}-${mm}-01`, `${y}-${mm}-${String(last).padStart(2, '0')}`);
  }

  getCustomRangeReport(startDate: string, endDate: string): Observable<SalesReport> {
    return this.build(startDate, endDate);
  }

  private build(from: string, to: string): Observable<SalesReport> {
    return forkJoin([this.sales.getAllSales(), this.products.getAllProducts()]).pipe(
      map(([sales, products]) => AnalyticsService.compute(
        sales.filter((s) => s.status !== 'ANNULEE' && AnalyticsService.day(s.saleDate) >= from
          && AnalyticsService.day(s.saleDate) <= to), products, from, to))
    );
  }

  private static compute(sales: SaleView[], products: Product[], from: string, to: string): SalesReport {
    const cost = new Map(products.map((p) => [p.id!, p.costPrice || 0]));
    const byProduct = new Map<number, ProductSales>();
    const byDay = new Map<string, DailySales>();
    for (let d = new Date(from + 'T00:00:00'); AnalyticsService.iso(d) <= to; d.setDate(d.getDate() + 1)) {
      byDay.set(AnalyticsService.iso(d), { date: AnalyticsService.iso(d), revenue: 0, profit: 0, salesCount: 0 });
    }
    let totalHt = 0, totalTva = 0, totalTtc = 0, totalProfit = 0, totalItems = 0;

    for (const s of sales) {
      totalHt += s.totalHt; totalTva += s.totalTva; totalTtc += s.totalTtc;
      let saleProfit = 0;
      for (const i of s.items) {
        const profit = i.subTotal - (cost.get(i.product.id) || 0) * i.quantity;
        saleProfit += profit;
        totalItems += i.quantity;
        const ps = byProduct.get(i.product.id) || { productId: i.product.id, productName: i.product.name,
          quantitySold: 0, totalRevenue: 0, totalProfit: 0, profitMargin: 0 };
        ps.quantitySold += i.quantity; ps.totalRevenue += i.subTotal; ps.totalProfit += profit;
        byProduct.set(i.product.id, ps);
      }
      totalProfit += saleProfit;
      const day = byDay.get(AnalyticsService.day(s.saleDate));
      if (day) { day.revenue += s.totalTtc; day.profit = (day.profit || 0) + saleProfit; day.salesCount++; }
    }
    const topProducts = [...byProduct.values()]
      .map((p) => ({ ...p, profitMargin: p.totalRevenue > 0 ? (100 * p.totalProfit) / p.totalRevenue : 0 }))
      .sort((a, b) => b.totalRevenue - a.totalRevenue)
      .slice(0, 10);
    const vatRate = totalHt > 0 ? Math.round((totalTva / totalHt) * 100) / 100 : 0.19;
    return {
      totalRevenue: totalTtc,
      totalHt,
      totalTva,
      totalProfit,
      totalSales: sales.length,
      totalItems,
      averageOrderValue: sales.length ? totalTtc / sales.length : 0,
      topProducts,
      vatBreakdown: sales.length ? [{ vatRate, baseAmount: totalHt, vatAmount: totalTva,
        totalAmount: totalHt + totalTva, transactionCount: sales.length }] : [],
      dailySales: [...byDay.values()],
    };
  }

  /** Date locale AAAA-MM-JJ (pas toISOString, qui passe en UTC). */
  static iso(d: Date): string {
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  }

  private static day(instant: string): string {
    return AnalyticsService.iso(new Date(instant));
  }
}
