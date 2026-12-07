import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { SupplierService, Supplier } from '../../core/services/supplier.service';

@Component({
  selector: 'app-supplier-form',
  templateUrl: './supplier-form.component.html',
  styleUrls: ['./supplier-form.component.css'],
  standalone: false,
})
export class SupplierFormComponent implements OnInit {
  supplierForm: FormGroup;
  isEditMode = false;
  supplierId?: number;

  constructor(
    private fb: FormBuilder,
    private supplierService: SupplierService,
    private router: Router,
    private route: ActivatedRoute
  ) {
    this.supplierForm = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(2)]],
      email: ['', [Validators.email]],
      phone: [''],
      address: [''],
      fiscalNumber: [''],  // Tunisian fiscal number
    });
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.isEditMode = true;
      this.supplierId = +id;
      this.loadSupplier(this.supplierId);
    }
  }

  loadSupplier(id: number): void {
    this.supplierService.getSupplierById(id).subscribe({
      next: (supplier) => {
        this.supplierForm.patchValue(supplier);
      },
      error: (error) => {
        console.error('Error loading supplier:', error);
        alert('Failed to load supplier');
      },
    });
  }

  onSubmit(): void {
    if (this.supplierForm.valid) {
      const supplierData: Supplier = this.supplierForm.value;

      if (this.isEditMode && this.supplierId) {
        this.supplierService.updateSupplier(this.supplierId, supplierData).subscribe({
          next: () => {
            alert('Supplier updated successfully');
            this.router.navigate(['/purchases/suppliers']);
          },
          error: (error) => {
            console.error('Error updating supplier:', error);
            alert('Failed to update supplier');
          },
        });
      } else {
        this.supplierService.createSupplier(supplierData).subscribe({
          next: () => {
            alert('Supplier created successfully');
            this.router.navigate(['/purchases/suppliers']);
          },
          error: (error) => {
            console.error('Error creating supplier:', error);
            alert('Failed to create supplier');
          },
        });
      }
    }
  }

  onCancel(): void {
    this.router.navigate(['/purchases/suppliers']);
  }
}
