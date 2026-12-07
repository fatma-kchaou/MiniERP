import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { ClientService, Client } from '../../core/services/client.service';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-client-form',
  templateUrl: './client-form.component.html',
  styleUrls: ['./client-form.component.css'],
  standalone: false,
})
export class ClientFormComponent implements OnInit {
  client: Client = {
    name: '',
    email: '',
    phone: '',
    address: '',
    fiscalNumber: '',
  };
  isEditMode = false;
  clientId?: number;
  loading = false;
  submitting = false;

  constructor(
    private clientService: ClientService,
    private route: ActivatedRoute,
    private router: Router,
    private toast: ToastService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'new') {
      this.isEditMode = true;
      this.clientId = +id;
      this.loadClient(this.clientId);
    }
  }

  loadClient(id: number): void {
    this.loading = true;
    this.clientService.getClientById(id).subscribe({
      next: (data) => {
        this.client = data;
        this.loading = false;
      },
      error: (err) => {
        console.error('Error loading client:', err);
        this.toast.error('Failed to load client');
        this.loading = false;
        this.router.navigate(['/clients']);
      },
    });
  }

  onSubmit(): void {
    if (!this.client.name || this.client.name.trim() === '') {
      this.toast.error('Client name is required');
      return;
    }

    this.submitting = true;

    if (this.isEditMode && this.clientId) {
      this.clientService.updateClient(this.clientId, this.client).subscribe({
        next: () => {
          this.toast.success('Client updated successfully');
          this.router.navigate(['/clients']);
        },
        error: (err) => {
          console.error('Error updating client:', err);
          this.toast.error('Failed to update client');
          this.submitting = false;
        },
      });
    } else {
      this.clientService.createClient(this.client).subscribe({
        next: () => {
          this.toast.success('Client created successfully');
          this.router.navigate(['/clients']);
        },
        error: (err) => {
          console.error('Error creating client:', err);
          this.toast.error('Failed to create client');
          this.submitting = false;
        },
      });
    }
  }

  cancel(): void {
    this.router.navigate(['/clients']);
  }
}
