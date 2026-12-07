import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormsModule } from '@angular/forms';
import { RouterModule, Routes } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';

import { SalesHistoryComponent } from './sales-history/sales-history.component';
import { InvoiceComponent } from './invoice/invoice.component';
import { PosComponent } from './pos/pos.component';
import { ClientListComponent } from './client-list/client-list.component';
import { ClientFormComponent } from './client-form/client-form.component';

const routes: Routes = [
  { path: '', redirectTo: 'history', pathMatch: 'full' },
  { path: 'history', component: SalesHistoryComponent },
  { path: 'invoice/:id', component: InvoiceComponent },
  { path: 'pos', component: PosComponent },
  { path: 'clients', component: ClientListComponent },
  { path: 'clients/add', component: ClientFormComponent },
  { path: 'clients/edit/:id', component: ClientFormComponent },
];

@NgModule({
  declarations: [
    SalesHistoryComponent,
    InvoiceComponent,
    PosComponent,
    ClientListComponent,
    ClientFormComponent,
  ],
  imports: [
    CommonModule,
    ReactiveFormsModule,
    FormsModule,
    MatIconModule,
    RouterModule.forChild(routes),
  ],
})
export class SalesModule {}
