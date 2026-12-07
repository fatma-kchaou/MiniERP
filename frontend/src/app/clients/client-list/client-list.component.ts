import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { ClientService, Client } from '../../core/services/client.service';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-client-list',
  templateUrl: './client-list.component.html',
  styleUrls: ['./client-list.component.css'],
  standalone: false,
})
export class ClientListComponent implements OnInit {
  clients: Client[] = [];
  filteredClients: Client[] = [];
  searchTerm: string = '';
  loading = true;
  error = false;
  selectedClient: Client | null = null;

  constructor(
    private clientService: ClientService,
    private router: Router,
    private toast: ToastService
  ) {}

  ngOnInit(): void {
    this.loadClients();
  }

  loadClients(): void {
    this.loading = true;
    this.error = false;
    this.clientService.getAllClients().subscribe({
      next: (data) => {
        this.clients = data;
        this.filteredClients = data;
        this.loading = false;
      },
      error: (err) => {
        console.error('Error loading clients:', err);
        this.error = true;
        this.toast.error('Impossible de charger les clients');
        this.loading = false;
      },
    });
  }

  filterClients(): void {
    const term = this.searchTerm.toLowerCase();
    this.filteredClients = this.clients.filter(
      (client) =>
        client.name.toLowerCase().includes(term) ||
        client.email?.toLowerCase().includes(term) ||
        client.phone?.toLowerCase().includes(term) ||
        client.fiscalNumber?.toLowerCase().includes(term)
    );
  }

  initials(name: string): string { return name.split(/\s+/).slice(0,2).map(v=>v[0]).join('').toUpperCase(); }
  openClient(client: Client): void { this.selectedClient = client; }
  closeClient(): void { this.selectedClient = null; }

  addClient(): void {
    this.router.navigate(['/clients/new']);
  }

  editClient(id: number): void {
    this.router.navigate(['/clients/edit', id]);
  }

  deleteClient(client: Client): void {
    if (confirm(`Supprimer définitivement « ${client.name} » ?`)) {
      this.clientService.deleteClient(client.id!).subscribe({
        next: () => {
          this.toast.success('Client supprimé');
          this.loadClients();
        },
        error: (err) => {
          console.error('Error deleting client:', err);
          this.toast.error('Suppression du client impossible');
        },
      });
    }
  }
}
