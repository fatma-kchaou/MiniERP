import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface ForecastPoint {
  date: string;
  dayOfWeek: string;
  predictedTtc: number;
  lowerTtc: number;
  upperTtc: number;
}

export interface Forecast {
  historyFrom: string;
  historyTo: string;
  horizonDays: number;
  method: string;
  trendPerDayTtc: number;
  r2: number;
  backtestErrorPercent: number | null;
  weeklyFactors: Record<string, number>;
  totalPredictedTtc: number;
  points: ForecastPoint[];
}

export interface Anomaly {
  label: string;
  valueTtc: number;
  score: number;
  direction: 'PIC' | 'CHUTE';
}

export interface AnomalyReport {
  from: string;
  to: string;
  threshold: number;
  medianDailyTtc: number;
  daysAnalysed: number;
  anomalousDays: Anomaly[];
  medianSaleTtc: number;
  salesAnalysed: number;
  anomalousSales: Anomaly[];
}

export interface Insights {
  from: string;
  to: string;
  salesCount: number;
  revenueTtc: number;
  averagePerDayTtc: number;
  weekOverWeekPercent: number | null;
  bestDay: string | null;
  weakestDay: string | null;
  forecastNext7DaysTtc: number | null;
  anomaliesCount: number;
  messages: string[];
}

export interface RestockSuggestion {
  productId: number;
  name: string;
  stockQuantity: number;
  minStockLevel: number;
  dailyVelocity: number;
  daysLeft: number | null;
  stockoutDate: string | null;
  suggestedQuantity: number;
}

export interface RestockResponse {
  historyDays: number;
  coverDays: number;
  suggestions: RestockSuggestion[];
  method: string;
}

/** Partie IA d'analytics-service : /api/v1/analytics/ai/* (ADMIN, MANAGER ; demo-data : ADMIN). */
@Injectable({
  providedIn: 'root',
})
export class AiService {
  private apiUrl = `${environment.apiUrl}/analytics/ai`;

  constructor(private http: HttpClient) {}

  forecast(days = 7, history = 60): Observable<Forecast> {
    const params = new HttpParams().set('days', days).set('history', history);
    return this.http.get<Forecast>(`${this.apiUrl}/forecast`, { params });
  }

  anomalies(from?: string, to?: string, threshold = 3.5): Observable<AnomalyReport> {
    let params = new HttpParams().set('threshold', threshold);
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<AnomalyReport>(`${this.apiUrl}/anomalies`, { params });
  }

  insights(history = 30): Observable<Insights> {
    return this.http.get<Insights>(`${this.apiUrl}/insights`, { params: new HttpParams().set('history', history) });
  }

  restock(historyDays = 30, coverDays = 14): Observable<RestockResponse> {
    const params = new HttpParams().set('historyDays', historyDays).set('coverDays', coverDays);
    return this.http.get<RestockResponse>(`${this.apiUrl}/restock`, { params });
  }

  createDemoData(days = 90): Observable<{ days: number; sales: number; message: string }> {
    return this.http.post<any>(`${this.apiUrl}/demo-data`, null, { params: new HttpParams().set('days', days) });
  }

  clearDemoData(): Observable<{ days: number; sales: number; message: string }> {
    return this.http.delete<any>(`${this.apiUrl}/demo-data`);
  }
}
