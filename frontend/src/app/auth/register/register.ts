import { ChangeDetectorRef, Component } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { AuthService } from '../../core/services/auth.service';
import { Router } from '@angular/router';

@Component({
  selector: 'app-register',
  templateUrl: './register.component.html',
  styleUrls: ['./register.component.css'],
  standalone: false,
})
export class Register {
  registerForm: FormGroup;
  error: string = '';
  submitting = false;

  constructor(private fb: FormBuilder, private authService: AuthService, private router: Router,
              private cdr: ChangeDetectorRef) {
    this.registerForm = this.fb.group({
      fullName: [''],
      email: ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required, Validators.minLength(6)]],
    });
  }

  onSubmit() {
    if (!this.registerForm.valid) {
      return;
    }
    this.submitting = true;
    this.error = '';
    // Inscription publique : auth-service crée toujours un compte CASHIER (les autres rôles : page Utilisateurs, ADMIN)
    this.authService.register(this.registerForm.value).subscribe({
      next: () => this.router.navigate(['/auth/login'], {
        queryParams: { registered: 1, email: this.registerForm.value.email },
      }),
      error: (err) => {
        this.submitting = false;
        this.error = err.error?.message || 'Inscription impossible';
        const fields = err.error?.fieldErrors;
        if (fields) {
          this.error += ' : ' + Object.entries(fields).map(([k, v]) => `${k} ${v}`).join(', ');
        }
        this.cdr.detectChanges();
      },
    });
  }
}
