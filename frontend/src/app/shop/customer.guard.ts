import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../core/services/auth.service';

/**
 * Pages réservées à un client connecté (/boutique/commande, /boutique/mes-commandes).
 * Sinon : redirection vers la connexion boutique, puis retour à la page demandée.
 */
export const customerGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (auth.isLoggedIn() && auth.hasRole('CUSTOMER')) {
    return true;
  }
  return router.createUrlTree(['/boutique/connexion'], { queryParams: { retour: state.url } });
};
