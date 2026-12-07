import { ChangeDetectorRef, Component } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { AuthService } from '../../core/services/auth.service';
import { ActivatedRoute, Router } from '@angular/router';

@Component({
  selector: 'app-login',
  templateUrl: './login.component.html',
  styleUrls: ['./login.component.css'],
  standalone: false,
})
export class Login {
  loginForm: FormGroup;
  error: string = '';
  info: string = '';
  submitting = false;
  passwordVisible = false;

  // Application « zoneless » (Angular 21, sans zone.js) : après une réponse HTTP on demande l'affichage.
  constructor(private fb: FormBuilder, private authService: AuthService, private router: Router,
              route: ActivatedRoute, private cdr: ChangeDetectorRef) {
    this.loginForm = this.fb.group({
      email: [route.snapshot.queryParamMap.get('email') || '', [Validators.required, Validators.email]],
      password: ['', Validators.required],
    });
    if (route.snapshot.queryParamMap.get('registered')) {
      this.info = 'Compte créé (rôle CASHIER). Vous pouvez vous connecter.';
    }
  }

  togglePasswordVisibility() {
    this.passwordVisible = !this.passwordVisible;
  }

  onSubmit() {
    if (!this.loginForm.valid) {
      this.loginForm.markAllAsTouched();
      return;
    }
    this.submitting = true;
    this.error = '';
    // POST /api/v1/auth/login via la gateway : le jeton est enregistré par AuthService
    this.authService.login(this.loginForm.value).subscribe({
      // Un client de la boutique n'a pas accès à l'ERP : on le renvoie vers la boutique
      next: (res) => this.router.navigate([res?.user?.role === 'CUSTOMER' ? '/boutique' : '/dashboard']),
      error: (err) => {
        this.submitting = false;
        this.error = err.status === 0
          ? 'Serveur injoignable : la gateway (port 8090) est-elle démarrée ?'
          : err.error?.message || 'E-mail ou mot de passe incorrect';
        this.cdr.detectChanges();
      },
    });
  }
}
