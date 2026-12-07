import { Component } from '@angular/core';
import { ToastService, ToastMessage } from '../services/toast.service';
import { Observable } from 'rxjs';

@Component({
  selector: 'app-toast-container',
  standalone: false,
  template: `
    <div class="toast-container" *ngIf="(toasts$ | async)?.length">
      <div
        *ngFor="let t of toasts$ | async"
        class="toast"
        [class.success]="t.type === 'success'"
        [class.error]="t.type === 'error'"
      >
        <span>{{ t.message }}</span>
        <button type="button" aria-label="Dismiss" (click)="dismiss(t.id)">×</button>
      </div>
    </div>
  `,
})
export class ToastContainerComponent {
  toasts$!: Observable<ToastMessage[]>;
  constructor(private toastService: ToastService) {
    this.toasts$ = this.toastService.toasts$;
  }
  dismiss(id: number) {
    this.toastService.dismiss(id);
  }
}
