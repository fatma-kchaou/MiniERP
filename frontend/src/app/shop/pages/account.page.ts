import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../core/services/toast.service';
import { apiMessage } from '../shop.models';

/**
 * Connexion et inscription des clients de la boutique (rôle CUSTOMER).
 * Après connexion, retour à la page demandée (paramètre « retour »).
 */
@Component({
  selector: 'shop-account',
  imports: [FormsModule, RouterLink],
  template: `
    <div class="shop-auth-page">
      <section class="shop-auth-visual"><div><span>Votre espace privé</span><h1>Une expérience à votre mesure.</h1><p>Retrouvez vos commandes et poursuivez votre parcours en toute simplicité.</p></div></section>
      <div class="auth-card">
        <a class="auth-back" routerLink="/boutique"><span class="material-icons">arrow_back</span>Retour à la boutique</a>
        <div class="auth-brand">MiniERP <b>Boutique</b></div>
        <div class="auth-tabs">
          <a routerLink="/boutique/connexion" [queryParams]="{ retour: back }" [class.on]="mode() === 'login'">Connexion</a>
          <a routerLink="/boutique/inscription" [queryParams]="{ retour: back }" [class.on]="mode() === 'register'">Créer un compte</a>
        </div>

        <header class="auth-heading"><span>{{ mode() === 'login' ? 'Espace client' : 'Bienvenue' }}</span><h1>{{ mode() === 'login' ? 'Heureux de vous retrouver.' : 'Créez votre espace personnel.' }}</h1><p>{{ mode() === 'login' ? 'Accédez à vos commandes et reprenez votre parcours.' : 'Quelques informations suffisent pour commencer.' }}</p></header>
        @if (error()) { <div class="shop-alert"><span class="material-icons">error_outline</span>{{ error() }}</div> }

        <form #f="ngForm" (ngSubmit)="f.valid && submit()" novalidate>
          @if (mode() === 'register') {
            <label>Nom complet
              <input name="fullName" [(ngModel)]="fullName" required maxlength="120" autocomplete="name" />
            </label>
          }
          <label>E-mail
            <input name="email" type="email" [(ngModel)]="email" required email autocomplete="email" />
          </label>
          <label>Mot de passe
            <span class="password-field"><input name="password" [type]="passwordVisible() ? 'text' : 'password'" [(ngModel)]="password" required
                   [minlength]="mode() === 'register' ? 8 : 0"
                   [autocomplete]="mode() === 'register' ? 'new-password' : 'current-password'" /><button type="button" (click)="passwordVisible.set(!passwordVisible())" [attr.aria-label]="passwordVisible() ? 'Masquer le mot de passe' : 'Afficher le mot de passe'"><span class="material-icons">{{ passwordVisible() ? 'visibility_off' : 'visibility' }}</span></button></span>
            @if (mode() === 'register') { <small>8 caractères minimum</small> }
          </label>
          @if (mode() === 'register') { <label>Confirmer le mot de passe<input name="confirmPassword" type="password" [(ngModel)]="confirmPassword" required autocomplete="new-password" /></label> }
          <button type="submit" class="btn btn-lg btn-block" [disabled]="busy()">
            {{ busy() ? 'Veuillez patienter…' : mode() === 'login' ? 'Se connecter' : 'Créer mon compte' }}
          </button>
        </form>
        <p class="auth-foot">
          @if (mode() === 'login') {
            Nouveau client ? <a routerLink="/boutique/inscription" [queryParams]="{ retour: back }">Créez un compte</a>
          } @else {
            Déjà client ? <a routerLink="/boutique/connexion" [queryParams]="{ retour: back }">Connectez-vous</a>
          }
        </p>
      </div>
    </div>
  `,
})
export class AccountPage {
  mode = input<'login' | 'register'>('login');
  private auth = inject(AuthService);
  private router = inject(Router);
  private toast = inject(ToastService);
  readonly back: string = inject(ActivatedRoute).snapshot.queryParamMap.get('retour') || '/boutique';

  fullName = '';
  email = '';
  password = '';
  busy = signal(false);
  error = signal('');
  passwordVisible = signal(false);
  confirmPassword = '';

  submit(): void {
    if (this.mode() === 'register' && this.password !== this.confirmPassword) {
      this.error.set('Les mots de passe ne correspondent pas.');
      return;
    }
    this.busy.set(true);
    this.error.set('');
    const credentials = { email: this.email.trim(), password: this.password };
    const login$ = this.mode() === 'register'
      ? this.auth.register({ ...credentials, fullName: this.fullName.trim() }).pipe(switchMap(() => this.auth.login(credentials)))
      : this.auth.login(credentials);

    login$.subscribe({
      next: (res) => {
        this.busy.set(false);
        if (res.user?.role !== 'CUSTOMER') {
          // Compte employé : il ne peut pas commander en ligne, on l'envoie vers l'ERP
          this.toast.show('Compte employé : redirection vers l\'ERP', 'info');
          this.router.navigate(['/dashboard']);
          return;
        }
        this.toast.success(this.mode() === 'register' ? 'Bienvenue ! Votre compte est créé.' : 'Connexion réussie');
        this.router.navigateByUrl(this.back.startsWith('/boutique') ? this.back : '/boutique');
      },
      error: (e) => {
        this.busy.set(false);
        if (e?.status === 401) this.error.set('E-mail ou mot de passe incorrect');
        else if (e?.status === 409) this.error.set('Un compte existe déjà avec cet e-mail. Connectez-vous.');
        else this.error.set(apiMessage(e, 'Connexion impossible'));
      },
    });
  }
}
