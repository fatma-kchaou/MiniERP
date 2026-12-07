import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ProductService } from '../../core/services/product.service';
import { CategoryService, Category } from '../../core/services/category.service';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-product-form',
  templateUrl: './product-form.component.html',
  styleUrls: ['./product-form.component.css'],
  standalone: false,
})
export class ProductFormComponent implements OnInit {
  productForm: FormGroup;
  isEditMode = false;
  productId: number | null = null;
  categories: Category[] = [];
  loading: boolean = false;
  submitting: boolean = false;

  constructor(
    private fb: FormBuilder,
    private productService: ProductService,
    private categoryService: CategoryService,
    private router: Router,
    private route: ActivatedRoute,
    private toastService: ToastService
  ) {
    this.productForm = this.fb.group({
      name: ['', Validators.required],
      description: [''],
      category: [null],
      sku: ['', [Validators.required, Validators.maxLength(50)]],   // code article unique (inventory-service)
      price: [0, [Validators.required, Validators.min(0.001)]],
      costPrice: [0, [Validators.min(0)]],
      stockQuantity: [0, [Validators.required, Validators.min(0)]],
      minStockLevel: [5, Validators.min(0)],
      imageUrl: ['', [Validators.maxLength(500), Validators.pattern(/^(https?:\/\/|\/).*/)]],   // image de la boutique
    });
  }

  ngOnInit(): void {
    this.loadCategories();
    this.productId = Number(this.route.snapshot.paramMap.get('id'));
    if (this.productId) {
      this.isEditMode = true;
      this.loadProduct(this.productId);
    }
  }

  loadCategories(): void {
    this.categoryService.getAllCategories().subscribe({
      next: (categories) => {
        this.categories = categories;
      },
      error: (error) => {
        console.error('Error loading categories:', error);
        this.toastService.error('Failed to load categories');
      },
    });
  }

  loadProduct(id: number): void {
    this.loading = true;
    this.productService.getProductById(id).subscribe({
      next: (product) => {
        this.productForm.patchValue({
          name: product.name,
          description: product.description,
          category: product.category?.id || null,
          sku: product.sku,
          price: product.price,
          costPrice: product.costPrice,
          stockQuantity: product.stockQuantity,
          minStockLevel: product.minStockLevel,
          imageUrl: product.imageUrl || '',
        });
        // Le stock ne se modifie pas ici : il évolue par gRPC (ventes = ReserveStock, réceptions = AddStock)
        this.productForm.get('stockQuantity')?.disable();
        this.loading = false;
      },
      error: (error) => {
        console.error('Error loading product:', error);
        this.toastService.error('Failed to load product');
        this.loading = false;
        this.router.navigate(['/inventory']);
      },
    });
  }

  onSubmit(): void {
    if (!this.productForm.valid) {
      return;
    }
    this.submitting = true;
    const formValue = this.productForm.getRawValue();
    const product = {
      ...formValue,
      category: formValue.category ? { id: Number(formValue.category) } : null,
    };

    const operation =
      this.isEditMode && this.productId
        ? this.productService.updateProduct(this.productId, product)
        : this.productService.createProduct(product);

    operation.subscribe({
      next: () => {
        this.toastService.success(this.isEditMode ? 'Produit modifié' : 'Produit créé');
        this.router.navigate(['/inventory']);
      },
      error: (error) => {
        console.error('Error saving product:', error);
        this.toastService.error(error.error?.message || 'Enregistrement impossible');
        this.submitting = false;
      },
    });
  }

  cancel(): void {
    this.router.navigate(['/inventory']);
  }
}
