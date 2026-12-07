import { Component } from '@angular/core';
import { LoadingService } from '../services/loading.service';
import { Observable } from 'rxjs';

@Component({
  selector: 'app-loading-overlay',
  standalone: false,
  template: `
    <div class="loading-overlay" *ngIf="loading$ | async">
      <div class="spinner" aria-label="Loading"></div>
    </div>
  `,
})
export class LoadingOverlayComponent {
  loading$!: Observable<boolean>;
  constructor(private loadingService: LoadingService) {
    this.loading$ = this.loadingService.loading$;
  }
}
