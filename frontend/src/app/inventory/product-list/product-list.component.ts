import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { ProductService, Product } from '../../core/services/product.service';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../core/services/toast.service';
import { ActivatedRoute, Router } from '@angular/router';

@Component({
  selector: 'app-product-list',
  templateUrl: './product-list.component.html',
  styleUrls: ['./product-list.component.css'],
  standalone: false,
})
export class ProductListComponent implements OnInit {
  products: Product[] = [];
  filteredProducts: Product[] = [];
  searchTerm: string = '';
  categoryFilter: number | '' = '';
  stockFilter = '';
  loading = true;
  loadError = false;

  constructor(private productService: ProductService, private cdr: ChangeDetectorRef,
              private auth: AuthService, private toast: ToastService,
              private route: ActivatedRoute, private router: Router) {}

  /** Créer / modifier / supprimer un produit : ADMIN ou MANAGER (règle de la gateway). */
  canManage(): boolean {
    return this.auth.isManager();
  }

  ngOnInit(): void {
    const category = Number(this.route.snapshot.queryParamMap.get('category'));
    this.categoryFilter = category || '';
    this.loadProducts();
  }

  loadProducts(): void {
    this.loading = true;
    this.loadError = false;
    this.productService.getAllProducts().subscribe({
      next: (data) => {
        this.products = data;
        this.filteredProducts = [...data]; // Create new array reference
        this.loading = false;
        this.cdr.detectChanges(); // Manually trigger change detection
      },
      error: (error) => {
        console.error('Error loading products:', error);
        this.loadError = true;
        this.loading = false;
      },
    });
  }

  filterProducts(): void {
    this.filteredProducts = this.products.filter((p) => {
      const matchesSearch = p.name.toLowerCase().includes(this.searchTerm.toLowerCase()) ||
        (p.sku || '').toLowerCase().includes(this.searchTerm.toLowerCase()) ||
        !!p.category?.name?.toLowerCase().includes(this.searchTerm.toLowerCase());
      const matchesCategory = !this.categoryFilter || p.category?.id === this.categoryFilter;
      const matchesStock = !this.stockFilter || (this.stockFilter === 'low' ? !!p.lowStock : this.stockFilter === 'out' ? p.stockQuantity === 0 : p.stockQuantity > 0 && !p.lowStock);
      return matchesSearch && matchesCategory && matchesStock;
    });
  }

  get categories(): {id: number; name: string}[] {
    const values = new Map<number, string>();
    this.products.forEach(p => { if (p.category?.id) values.set(p.category.id, p.category.name); });
    return [...values].map(([id,name]) => ({id,name})).sort((a,b) => a.name.localeCompare(b.name));
  }
  get lowStockCount(): number { return this.products.filter((p) => p.lowStock).length; }
  get outOfStockCount(): number { return this.products.filter((p) => p.stockQuantity === 0).length; }

  resetFilters(): void {
    this.searchTerm = ''; this.categoryFilter = ''; this.stockFilter = '';
    this.router.navigate([], { queryParams: {}, replaceUrl: true });
    this.filterProducts();
  }

  deleteProduct(id: number): void {
    if (confirm('Supprimer ce produit ?')) {
      this.productService.deleteProduct(id).subscribe({
        next: () => {
          this.toast.success('Produit supprimé');
          this.loadProducts();
        },
        error: (err) => this.toast.error(err.error?.message || 'Suppression impossible'),
      });
    }
  }
}
