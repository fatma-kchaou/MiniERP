import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ClientService, Client } from '../../core/services/client.service';

@Component({
  selector: 'app-client-form',
  templateUrl: './client-form.component.html',
  styleUrls: ['./client-form.component.css'],
  standalone: false,
})
export class ClientFormComponent implements OnInit {
  clientForm: FormGroup;
  isEditMode = false;
  clientId?: number;

  constructor(
    private fb: FormBuilder,
    private clientService: ClientService,
    private router: Router,
    private route: ActivatedRoute
  ) {
    this.clientForm = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(2)]],
      email: ['', [Validators.email]],
      phone: [''],
      address: [''],
    });
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.isEditMode = true;
      this.clientId = +id;
      this.loadClient(this.clientId);
    }
  }

  loadClient(id: number): void {
    this.clientService.getClientById(id).subscribe({
      next: (client) => {
        this.clientForm.patchValue(client);
      },
      error: (error) => {
        console.error('Error loading client:', error);
        alert('Failed to load client');
      },
    });
  }

  onSubmit(): void {
    if (this.clientForm.valid) {
      const clientData: Client = this.clientForm.value;

      if (this.isEditMode && this.clientId) {
        this.clientService.updateClient(this.clientId, clientData).subscribe({
          next: () => {
            alert('Client updated successfully');
            this.router.navigate(['/sales/clients']);
          },
          error: (error) => {
            console.error('Error updating client:', error);
            alert('Failed to update client');
          },
        });
      } else {
        this.clientService.createClient(clientData).subscribe({
          next: () => {
            alert('Client created successfully');
            this.router.navigate(['/sales/clients']);
          },
          error: (error) => {
            console.error('Error creating client:', error);
            alert('Failed to create client');
          },
        });
      }
    }
  }

  onCancel(): void {
    this.router.navigate(['/sales/clients']);
  }
}
