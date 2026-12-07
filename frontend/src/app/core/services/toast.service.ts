import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';

export interface ToastMessage {
  id: number;
  type: 'success' | 'error' | 'info';
  message: string;
  timeout?: number;
}

@Injectable({ providedIn: 'root' })
export class ToastService {
  private readonly subject = new BehaviorSubject<ToastMessage[]>([]);
  readonly toasts$ = this.subject.asObservable();
  private id = 1;

  private push(toast: Omit<ToastMessage, 'id'>) {
    const t: ToastMessage = { id: this.id++, ...toast };
    this.subject.next([...this.subject.value, t]);
    if (t.timeout && t.timeout > 0) {
      setTimeout(() => this.dismiss(t.id), t.timeout);
    }
  }

  show(message: string, type: ToastMessage['type'] = 'info', timeout = 4000) {
    this.push({ type, message, timeout });
  }
  success(message: string, timeout = 3000) {
    this.show(message, 'success', timeout);
  }
  error(message: string, timeout = 5000) {
    this.show(message, 'error', timeout);
  }

  dismiss(id: number) {
    this.subject.next(this.subject.value.filter((t) => t.id !== id));
  }
}
