import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';
import { RouterModule, Routes } from '@angular/router';
import { PurchaseListComponent } from './purchase-list/purchase-list.component';
import { PurchaseFormComponent } from './purchase-form/purchase-form.component';
import { SupplierListComponent } from './supplier-list/supplier-list.component';
import { SupplierFormComponent } from './supplier-form/supplier-form.component';
import { MatIconModule } from '@angular/material/icon';

const routes: Routes = [
  { path: '', redirectTo: 'list', pathMatch: 'full' },
  { path: 'list', component: PurchaseListComponent },
  { path: 'add', component: PurchaseFormComponent },
  { path: 'suppliers', component: SupplierListComponent },
  { path: 'suppliers/add', component: SupplierFormComponent },
  { path: 'suppliers/edit/:id', component: SupplierFormComponent },
];

@NgModule({
  declarations: [
    PurchaseListComponent,
    PurchaseFormComponent,
    SupplierListComponent,
    SupplierFormComponent,
  ],
  imports: [CommonModule, FormsModule, ReactiveFormsModule, MatIconModule, RouterModule.forChild(routes)],
})
export class PurchasesModule {}
