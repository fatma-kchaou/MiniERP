import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { CategoryService, Category } from '../../core/services/category.service';
import { ToastService } from '../../core/services/toast.service';
import { ProductService, Product } from '../../core/services/product.service';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-category-list',
  templateUrl: './category-list.component.html',
  styleUrls: ['./category-list.component.css'],
  standalone: false,
})
export class CategoryListComponent implements OnInit {
  categories: Category[] = [];
  filteredCategories: Category[] = [];
  searchTerm: string = '';
  loading: boolean = true;
  error = false;
  products: Product[] = [];
  productsLoaded = false;

  constructor(
    private categoryService: CategoryService,
    private router: Router,
    private toastService: ToastService,
    private productService: ProductService,
    private auth: AuthService
  ) {}

  ngOnInit(): void {
    this.loadCategories();
    this.productService.getAllProducts().subscribe({next:p=>{this.products=p;this.productsLoaded=true;},error:()=>{this.productsLoaded=false;}});
  }

  canManage(): boolean { return this.auth.isManager(); }
  productCount(id?: number): number { return id ? this.products.filter(p=>p.category?.id===id).length : 0; }
  viewProducts(id?: number): void { if(id) this.router.navigate(['/inventory'],{queryParams:{category:id}}); }

  loadCategories(): void {
    this.loading = true;
    this.error = false;
    this.categoryService.getAllCategories().subscribe({
      next: (categories) => {
        this.categories = categories;
        this.filteredCategories = categories;
        this.loading = false;
      },
      error: (error) => {
        console.error('Error loading categories:', error);
        this.error = true;
        this.toastService.error('Impossible de charger les catégories');
        this.loading = false;
      },
    });
  }

  filterCategories(): void {
    const term = this.searchTerm.toLowerCase().trim();
    if (!term) {
      this.filteredCategories = this.categories;
      return;
    }

    this.filteredCategories = this.categories.filter(
      (category) =>
        category.name.toLowerCase().includes(term) ||
        (category.description && category.description.toLowerCase().includes(term))
    );
  }

  addCategory(): void {
    this.router.navigate(['/inventory/categories/new']);
  }

  editCategory(id: number): void {
    this.router.navigate(['/inventory/categories/edit', id]);
  }

  deleteCategory(category: Category): void {
    if (confirm(`Supprimer la catégorie « ${category.name} » ?`)) {
      this.categoryService.deleteCategory(category.id!).subscribe({
        next: () => {
          this.toastService.success('Catégorie supprimée');
          this.loadCategories();
        },
        error: (error) => {
          console.error('Error deleting category:', error);
          this.toastService.error(error.error?.message || 'Impossible de supprimer la catégorie');
        },
      });
    }
  }
}
