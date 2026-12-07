import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { UserService, User } from '../../core/services/user.service';
import { ToastService } from '../../core/services/toast.service';

/** Comptes gérés par auth-service (réservé ADMIN). */
@Component({
  selector: 'app-user-list',
  templateUrl: './user-list.component.html',
  styleUrls: ['./user-list.component.css'],
  standalone: false,
})
export class UserListComponent implements OnInit {
  users: User[] = [];
  filteredUsers: User[] = [];
  searchTerm: string = '';
  loading = true;
  error = false;

  constructor(private userService: UserService, private cdr: ChangeDetectorRef, private toast: ToastService) {}

  ngOnInit(): void {
    this.loadUsers();
  }

  loadUsers(): void {
    this.loading = true; this.error = false;
    this.userService.getAllUsers().subscribe({
      next: (data) => {
        this.users = data;
        this.filterUsers();
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: (error) => { this.loading = false; this.error = true; this.toast.error(error.error?.message || 'Impossible de charger les comptes'); },
    });
  }

  initials(user: User): string { const value=user.fullName||user.email; return value.split(/[\s@.]+/).slice(0,2).map(v=>v[0]).join('').toUpperCase(); }
  roleLabel(role: string): string { return role==='ADMIN'?'Administrateur':role==='MANAGER'?'Manager':role==='CASHIER'?'Caissier':role==='CUSTOMER'?'Client':role; }
  get activeCount(): number { return this.users.filter(user => user.enabled).length; }

  filterUsers(): void {
    const term = this.searchTerm.toLowerCase();
    this.filteredUsers = this.users.filter(
      (u) =>
        u.email.toLowerCase().includes(term) ||
        (u.fullName || '').toLowerCase().includes(term) ||
        u.role?.toLowerCase().includes(term)
    );
  }

  deleteUser(user: User): void {
    if (confirm(`Supprimer le compte ${user.email} ?`)) {
      this.userService.deleteUser(user.id!).subscribe({
        next: () => {
          this.toast.success('Compte supprimé');
          this.loadUsers();
        },
        error: (err) => this.toast.error(err.error?.message || 'Suppression impossible'),
      });
    }
  }
}
