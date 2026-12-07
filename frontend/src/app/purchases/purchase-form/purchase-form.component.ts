import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, FormArray, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { PurchaseService } from '../../core/services/purchase.service';
import { SupplierService, Supplier } from '../../core/services/supplier.service';
import { ProductService, Product } from '../../core/services/product.service';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-purchase-form',
  templateUrl: './purchase-form.component.html',
  styleUrls: ['./purchase-form.component.css'],
  standalone: false,
})
export class PurchaseFormComponent implements OnInit {
  purchaseForm: FormGroup;
  suppliers: Supplier[] = [];
  products: Product[] = [];
  submitting = false;

  constructor(
    private fb: FormBuilder,
    private purchaseService: PurchaseService,
    private supplierService: SupplierService,
    private productService: ProductService,
    private router: Router,
    private toast: ToastService
  ) {
    this.purchaseForm = this.fb.group({
      supplierId: ['', Validators.required],
      items: this.fb.array([]),
    });
  }

  ngOnInit(): void {
    this.loadSuppliers();
    this.loadProducts();
    this.addItem(); // Add initial item row
  }

  loadSuppliers(): void {
    this.supplierService.getAllSuppliers().subscribe({
      next: (data) => {
        this.suppliers = data;
      },
      error: (error) => {
        console.error('Error loading suppliers:', error);
      },
    });
  }

  loadProducts(): void {
    this.productService.getAllProducts().subscribe({
      next: (data) => {
        this.products = data;
      },
      error: (error) => {
        console.error('Error loading products:', error);
      },
    });
  }

  get items(): FormArray {
    return this.purchaseForm.get('items') as FormArray;
  }

  addItem(): void {
    const itemGroup = this.fb.group({
      productId: ['', Validators.required],
      quantity: [1, [Validators.required, Validators.min(1)]],
      unitCost: [0, [Validators.required, Validators.min(0.001)]],
    });
    this.items.push(itemGroup);
  }

  removeItem(index: number): void {
    this.items.removeAt(index);
  }

  calculateTotal(): number {
    let total = 0;
    this.items.controls.forEach((item) => {
      const quantity = item.get('quantity')?.value || 0;
      const unitCost = item.get('unitCost')?.value || 0;
      total += quantity * unitCost;
    });
    return total;
  }

  /** Propose le prix d'achat du produit choisi. */
  onProductChange(index: number): void {
    const group = this.items.at(index);
    const product = this.products.find((p) => p.id === Number(group.get('productId')?.value));
    if (product?.costPrice && !group.get('unitCost')?.value) {
      group.patchValue({ unitCost: product.costPrice });
    }
  }

  onSubmit(): void {
    if (!this.purchaseForm.valid || this.submitting) {
      return;
    }
    const value = this.purchaseForm.value;
    const purchase = {
      supplierId: Number(value.supplierId),
      items: value.items.map((i: any) => ({
        ...i,
        productName: this.products.find((p) => p.id === Number(i.productId))?.name,
      })),
    };
    this.submitting = true;
    this.purchaseService.createPurchase(purchase).subscribe({
      next: (p) => {
        this.submitting = false;
        this.toast.success(`Commande ${p.orderNumber} créée (statut COMMANDEE)`);
        this.router.navigate(['/purchases']);
      },
      error: (error) => {
        this.submitting = false;
        console.error('Error creating purchase:', error);
        this.toast.error(error.error?.message || 'Création de la commande impossible');
      },
    });
  }

  onCancel(): void {
    this.router.navigate(['/purchases']);
  }
}
