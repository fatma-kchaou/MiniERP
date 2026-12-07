import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { SupplierService, Supplier } from '../../core/services/supplier.service';

@Component({
  selector: 'app-supplier-list',
  templateUrl: './supplier-list.component.html',
  styleUrls: ['./supplier-list.component.css'],
  standalone: false,
})
export class SupplierListComponent implements OnInit {
  suppliers: Supplier[] = [];
  filteredSuppliers: Supplier[] = [];
  searchTerm: string = '';
  loading = true;
  loadError = false;

  constructor(private supplierService: SupplierService, private cdr: ChangeDetectorRef) {}

  ngOnInit(): void {
    this.loadSuppliers();
  }

  loadSuppliers(): void {
    this.loading = true;
    this.loadError = false;
    this.supplierService.getAllSuppliers().subscribe({
      next: (data) => {
        this.suppliers = data;
        this.filteredSuppliers = [...data];
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: (error) => {
        console.error('Error loading suppliers:', error);
        this.loading = false;
        this.loadError = true;
      },
    });
  }

  initials(name: string): string {
    return name.split(/\s+/).slice(0, 2).map(part => part[0]).join('').toUpperCase();
  }

  filterSuppliers(): void {
    this.filteredSuppliers = this.suppliers.filter(
      (s) =>
        s.name.toLowerCase().includes(this.searchTerm.toLowerCase()) ||
        s.email?.toLowerCase().includes(this.searchTerm.toLowerCase()) ||
        s.phone?.toLowerCase().includes(this.searchTerm.toLowerCase())
    );
  }

  deleteSupplier(id: number): void {
    if (confirm('Supprimer définitivement ce fournisseur ?')) {
      this.supplierService.deleteSupplier(id).subscribe(() => {
        this.loadSuppliers();
      });
    }
  }
}
