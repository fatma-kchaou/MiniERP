import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { Router } from '@angular/router';
import { environment } from '../../../environments/environment';

/** Réponse de POST /api/v1/auth/login et /refresh (auth-service). */
export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: { id: number; email: string; fullName?: string; role: string; enabled: boolean };
}

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private apiUrl = `${environment.apiUrl}/auth`;

  constructor(private http: HttpClient, private router: Router) {}

  /** credentials = { email, password } */
  login(credentials: { email: string; password: string }): Observable<TokenResponse> {
    return this.http
      .post<TokenResponse>(`${this.apiUrl}/login`, credentials)
      .pipe(tap((res) => this.storeSession(res)));
  }

  /** Inscription publique : le compte créé a le rôle CASHIER (aucun jeton renvoyé). */
  register(user: { email: string; password: string; fullName?: string }): Observable<any> {
    return this.http.post(`${this.apiUrl}/register`, user);
  }

  refreshToken(): Observable<TokenResponse> {
    const refreshToken = localStorage.getItem('refreshToken');
    return this.http
      .post<TokenResponse>(`${this.apiUrl}/refresh`, { refreshToken })
      .pipe(tap((res) => this.storeSession(res)));
  }

  /** JWT sans état : il suffit d'oublier les jetons côté navigateur. */
  logout(): void {
    this.clearTokens();
    this.router.navigate(['/auth/login']);
  }

  storeSession(res: TokenResponse): void {
    localStorage.setItem('token', res.accessToken);
    localStorage.setItem('refreshToken', res.refreshToken);
    localStorage.setItem('username', res.user?.fullName || res.user?.email || '');
    localStorage.setItem('email', res.user?.email || '');
    localStorage.setItem('role', res.user?.role || '');
  }

  private clearTokens(): void {
    ['token', 'refreshToken', 'username', 'email', 'role'].forEach((k) => localStorage.removeItem(k));
  }

  isLoggedIn(): boolean {
    return !!localStorage.getItem('token');
  }

  getUsername(): string {
    return localStorage.getItem('username') || '';
  }

  getRole(): string | null {
    return localStorage.getItem('role');
  }

  hasRole(role: string): boolean {
    return this.getRole() === role;
  }

  hasAnyRole(roles: string[]): boolean {
    const userRole = this.getRole();
    return userRole ? roles.includes(userRole) : false;
  }

  /** ADMIN ou MANAGER : achats, statistiques, IA (mêmes règles que la gateway). */
  isManager(): boolean {
    return this.hasAnyRole(['ADMIN', 'MANAGER']);
  }
}
