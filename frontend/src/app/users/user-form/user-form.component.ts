import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { UserService, User } from '../../core/services/user.service';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-user-form',
  templateUrl: './user-form.component.html',
  styleUrls: ['./user-form.component.css'],
  standalone: false,
})
export class UserFormComponent implements OnInit {
  userForm: FormGroup;
  isEditMode = false;
  userId?: number;
  roles = ['ADMIN', 'MANAGER', 'CASHIER'];

  constructor(
    private fb: FormBuilder,
    private userService: UserService,
    private router: Router,
    private route: ActivatedRoute,
    private toast: ToastService
  ) {
    this.userForm = this.fb.group({
      email: ['', [Validators.required, Validators.email]],
      fullName: [''],
      password: ['', [Validators.minLength(6)]],
      role: ['CASHIER', Validators.required],
      enabled: [true],
    });
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.isEditMode = true;
      this.userId = +id;
      this.loadUser(this.userId);
    } else {
      this.userForm.get('password')?.setValidators([Validators.required, Validators.minLength(6)]);
      this.userForm.get('password')?.updateValueAndValidity();
    }
  }

  loadUser(id: number): void {
    this.userService.getUserById(id).subscribe({
      next: (user) => this.userForm.patchValue({
        email: user.email, fullName: user.fullName, role: user.role, enabled: user.enabled,
      }),
      error: (error) => this.toast.error(error.error?.message || 'Compte introuvable'),
    });
  }

  onSubmit(): void {
    if (!this.userForm.valid) {
      return;
    }
    const user: User = this.userForm.value;
    const op = this.isEditMode && this.userId
      ? this.userService.updateUser(this.userId, user)       // mot de passe vide = inchangé
      : this.userService.createUser(user);
    op.subscribe({
      next: () => {
        this.toast.success(this.isEditMode ? 'Compte modifié' : 'Compte créé');
        this.router.navigate(['/users']);
      },
      error: (error) => {
        const fields = error.error?.fieldErrors;
        this.toast.error(fields
          ? Object.entries(fields).map(([k, v]) => `${k} : ${v}`).join(', ')
          : error.error?.message || 'Enregistrement impossible');
      },
    });
  }

  onCancel(): void {
    this.router.navigate(['/users']);
  }
}
