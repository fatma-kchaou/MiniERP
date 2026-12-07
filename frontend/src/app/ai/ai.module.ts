import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule, Routes } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';

import { AiDashboardComponent } from './ai-dashboard.component';

const routes: Routes = [{ path: '', component: AiDashboardComponent }];

/** Écran de la partie IA d'analytics-service (REST /api/v1/analytics/ai via la gateway). */
@NgModule({
  declarations: [AiDashboardComponent],
  imports: [CommonModule, FormsModule, MatIconModule, MatProgressSpinnerModule, RouterModule.forChild(routes)],
})
export class AiModule {}
