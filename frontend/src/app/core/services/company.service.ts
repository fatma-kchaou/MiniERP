import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, catchError, map, of, shareReplay, tap } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface CompanyInfo {
  name: string;
  address: string;
  nif: string;
  rc: string;
  capital: string;
  phone: string;
  email: string;
  updatedAt?: string;
  updatedBy?: string;
}

interface CompanyResponse {
  name: string;
  address?: string;
  fiscalNumber: string;
  tradeRegister?: string;
  capital?: string;
  phone?: string;
  email?: string;
  updatedAt?: string;
  updatedBy?: string;
}

/**
 * Informations de l'entreprise, stockées dans la base de sales-service (GET/PUT /api/v1/company) :
 * en-tête des factures et matricule fiscal envoyé à la plateforme e-facture. Modification réservée à ADMIN.
 */
@Injectable({
  providedIn: 'root',
})
export class CompanyService {
  private apiUrl = `${environment.apiUrl}/company`;
  private cache$?: Observable<CompanyInfo>;

  constructor(private http: HttpClient) {}

  getCompanyInfo(): Observable<CompanyInfo> {
    this.cache$ ??= this.http.get<CompanyResponse>(this.apiUrl).pipe(
      map(CompanyService.toInfo),
      // service indisponible : on affiche les valeurs de configuration plutôt qu'une page vide
      catchError(() => {
        this.cache$ = undefined;   // pas de mise en cache d'un échec : on réessaiera au prochain affichage
        return of(environment.company as CompanyInfo);
      }),
      shareReplay(1),
    );
    return this.cache$;
  }

  updateCompanyInfo(info: CompanyInfo): Observable<CompanyInfo> {
    return this.http.put<CompanyResponse>(this.apiUrl, {
      name: info.name, address: info.address, fiscalNumber: info.nif, tradeRegister: info.rc,
      capital: info.capital, phone: info.phone, email: info.email,
    }).pipe(
      map(CompanyService.toInfo),
      tap((saved) => (this.cache$ = of(saved))),
    );
  }

  private static toInfo(c: CompanyResponse): CompanyInfo {
    return {
      name: c.name, address: c.address ?? '', nif: c.fiscalNumber, rc: c.tradeRegister ?? '',
      capital: c.capital ?? '', phone: c.phone ?? '', email: c.email ?? '',
      updatedAt: c.updatedAt, updatedBy: c.updatedBy,
    };
  }
}
