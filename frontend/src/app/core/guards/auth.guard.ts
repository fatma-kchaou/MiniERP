import { Injectable } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivate, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { ToastService } from '../services/toast.service';

/**
 * Connecté obligatoire. Si la route déclare data: { roles: [...] }, le rôle doit en faire partie
 * (mêmes règles que la gateway : la gateway reste la vraie protection, ceci évite juste des pages vides).
 */
@Injectable({
  providedIn: 'root'
})
export class AuthGuard implements CanActivate {

  constructor(private router: Router, private auth: AuthService, private toast: ToastService) {}

  canActivate(route: ActivatedRouteSnapshot): boolean {
    if (!this.auth.isLoggedIn()) {
      this.router.navigate(['/auth/login']);
      return false;
    }
    const roles = route.data?.['roles'] as string[] | undefined;
    if (roles && !this.auth.hasAnyRole(roles)) {
      this.toast.error('Votre rôle ne permet pas d\'ouvrir cette page');
      this.router.navigate(['/dashboard']);
      return false;
    }
    return true;
  }
}
