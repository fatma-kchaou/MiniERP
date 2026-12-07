import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { ClientService, Client } from '../../core/services/client.service';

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

  constructor(private clientService: ClientService, private cdr: ChangeDetectorRef) {}

  ngOnInit(): void {
    this.loadClients();
  }

  loadClients(): void {
    this.clientService.getAllClients().subscribe({
      next: (data) => {
        console.log('Clients loaded:', data);
        this.clients = data;
        this.filteredClients = [...data];
        this.cdr.detectChanges();
      },
      error: (error) => {
        console.error('Error loading clients:', error);
      },
    });
  }

  filterClients(): void {
    this.filteredClients = this.clients.filter(
      (c) =>
        c.name.toLowerCase().includes(this.searchTerm.toLowerCase()) ||
        c.email?.toLowerCase().includes(this.searchTerm.toLowerCase()) ||
        c.phone?.toLowerCase().includes(this.searchTerm.toLowerCase())
    );
  }

  deleteClient(id: number): void {
    if (confirm('Are you sure you want to delete this client?')) {
      this.clientService.deleteClient(id).subscribe(() => {
        this.loadClients();
      });
    }
  }
}
