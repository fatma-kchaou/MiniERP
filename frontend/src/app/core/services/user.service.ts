import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface User {
  id?: number;
  email: string;
  /** Ancien nom affiché dans les écrans : l'e-mail est l'identifiant de connexion. */
  username?: string;
  fullName?: string;
  password?: string;
  role: string;
  enabled?: boolean;
  createdAt?: string;
}

/** Gestion des comptes : auth-service, réservé ADMIN (règle appliquée par la gateway). */
@Injectable({
  providedIn: 'root',
})
export class UserService {
  private apiUrl = `${environment.apiUrl}/users`;

  constructor(private http: HttpClient) {}

  private static toUser(u: any): User {
    return { ...u, username: u.email };
  }

  private static toRequest(u: User) {
    return {
      email: u.email,
      password: u.password || null,
      fullName: u.fullName || null,
      role: u.role,
      enabled: u.enabled ?? true,
    };
  }

  getAllUsers(): Observable<User[]> {
    return this.http.get<any[]>(this.apiUrl).pipe(map((l) => l.map(UserService.toUser)));
  }

  getUserById(id: number): Observable<User> {
    return this.http.get<any>(`${this.apiUrl}/${id}`).pipe(map(UserService.toUser));
  }

  createUser(user: User): Observable<User> {
    return this.http.post<any>(this.apiUrl, UserService.toRequest(user)).pipe(map(UserService.toUser));
  }

  updateUser(id: number, user: User): Observable<User> {
    return this.http.put<any>(`${this.apiUrl}/${id}`, UserService.toRequest(user)).pipe(map(UserService.toUser));
  }

  deleteUser(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
