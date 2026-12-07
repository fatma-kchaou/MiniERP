import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatButtonModule } from '@angular/material/button';
import { ReactiveFormsModule } from '@angular/forms';
import { CompanyRoutingModule } from './company-routing.module';
import { CompanyInfoComponent } from './company-info.component';

@NgModule({
  declarations: [CompanyInfoComponent],
  imports: [CommonModule, MatIconModule, MatProgressSpinnerModule, MatButtonModule, ReactiveFormsModule, CompanyRoutingModule],
})
export class CompanyModule {}
