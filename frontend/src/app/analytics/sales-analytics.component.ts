import { Component, OnInit } from '@angular/core';
import { AnalyticsService, SalesReport } from '../core/services/analytics.service';
import { ToastService } from '../core/services/toast.service';

@Component({
  selector: 'app-sales-analytics',
  templateUrl: './sales-analytics.component.html',
  styleUrls: ['./sales-analytics.component.css'],
  standalone: false,
})
export class SalesAnalyticsComponent implements OnInit {
  report: SalesReport | null = null;
  loading: boolean = false;
  errorMessage: string = '';
  selectedPeriod: 'daily' | 'weekly' | 'monthly' | 'custom' = 'daily';
  selectedDate: string = '';
  customStartDate: string = '';
  customEndDate: string = '';
  selectedYear: number = new Date().getFullYear();
  selectedMonth: number = new Date().getMonth() + 1;

  constructor(private analyticsService: AnalyticsService, private toastService: ToastService) {}

  ngOnInit(): void {
    this.selectedDate = this.getTodayDate();
    this.customStartDate = this.getFirstDayOfMonth();
    this.customEndDate = this.getTodayDate();
    this.loadReport();
  }

  loadReport(): void {
    this.loading = true;
    this.errorMessage = '';
    let request;

    switch (this.selectedPeriod) {
      case 'daily':
        request = this.analyticsService.getDailyReport(this.selectedDate);
        break;
      case 'weekly':
        request = this.analyticsService.getWeeklyReport(this.selectedDate);
        break;
      case 'monthly':
        request = this.analyticsService.getMonthlyReport(this.selectedYear, this.selectedMonth);
        break;
      case 'custom':
        if (!this.customStartDate || !this.customEndDate) {
          this.toastService.error('Choisissez la date de début et la date de fin');
          this.loading = false;
          return;
        }
        request = this.analyticsService.getCustomRangeReport(
          this.customStartDate,
          this.customEndDate
        );
        break;
    }

    request.subscribe({
      next: (report) => {
        this.report = report;
        this.errorMessage = '';
        this.loading = false;
      },
      error: (error) => {
        console.error('Error loading analytics:', error);
        this.errorMessage = error.error?.message || 'Impossible de calculer le rapport';
        this.report = null;
        this.toastService.error(this.errorMessage);
        this.loading = false;
      },
    });
  }

  onPeriodChange(): void {
    this.loadReport();
  }

  getVatRateLabel(rate: number): string {
    return `${(rate * 100).toFixed(0)}%`;
  }

  getProfitMarginClass(margin: number): string {
    if (margin >= 30) return 'high';
    if (margin >= 15) return 'medium';
    return 'low';
  }

  getMaxRevenue(): number {
    if (!this.report || !this.report.dailySales || this.report.dailySales.length === 0) {
      return 1;
    }
    return Math.max(...this.report.dailySales.map((d) => d.revenue));
  }

  private getTodayDate(): string {
    return AnalyticsService.iso(new Date());
  }

  private getFirstDayOfMonth(): string {
    const now = new Date();
    return AnalyticsService.iso(new Date(now.getFullYear(), now.getMonth(), 1));
  }
}
