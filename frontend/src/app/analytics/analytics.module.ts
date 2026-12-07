import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule, Routes } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';

import { SalesAnalyticsComponent } from './sales-analytics.component';

const routes: Routes = [{ path: '', component: SalesAnalyticsComponent }];

@NgModule({
  declarations: [SalesAnalyticsComponent],
  imports: [
    CommonModule,
    FormsModule,
    MatIconModule,
    MatProgressSpinnerModule,
    RouterModule.forChild(routes),
  ],
})
export class AnalyticsModule {}
