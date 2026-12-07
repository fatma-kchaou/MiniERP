import { Injectable, computed, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

export interface ChatMessage {
  role: 'user' | 'assistant';
  text: string;
  source?: 'GEMINI' | 'REGLES';
  error?: boolean;
}

interface ChatResponse {
  answer: string;
  source: 'GEMINI' | 'REGLES';
  model: string | null;
  fallbackReason: string | null;
  dataUsed: string[];
}

/**
 * Assistant « MiniERP AI » : POST /api/v1/analytics/ai/chat (analytics-service, ADMIN et MANAGER).
 * Le backend rassemble les chiffres de l'ERP puis interroge l'API Gemini (repli par règles si Gemini tombe).
 */
@Injectable({ providedIn: 'root' })
export class AiAssistantService {
  private readonly url = `${environment.apiUrl}/analytics/ai/chat`;

  readonly open = signal(false);
  readonly draft = signal('');
  readonly messages = signal<ChatMessage[]>([]);
  readonly sending = signal(false);
  /** null = pas encore de réponse ; true = Gemini a répondu ; false = repli local. */
  readonly geminiOnline = signal<boolean | null>(null);
  readonly canSend = computed(() => !this.sending() && this.draft().trim().length > 0 && this.allowed());

  constructor(private http: HttpClient, private auth: AuthService) {}

  /** L'assistant est réservé aux responsables (mêmes règles que la gateway). */
  allowed(): boolean {
    return this.auth.isManager();
  }

  show(): void { this.open.set(true); }
  hide(): void { this.open.set(false); }
  setDraft(value: string): void { this.draft.set(value); }
  reset(): void { this.messages.set([]); this.geminiOnline.set(null); }

  send(): void {
    const question = this.draft().trim();
    if (!question || this.sending() || !this.allowed()) return;
    const history = this.messages().filter(m => !m.error).slice(-6).map(m => ({ role: m.role, text: m.text }));
    this.messages.update(list => [...list, { role: 'user', text: question }]);
    this.draft.set('');
    this.sending.set(true);

    this.http.post<ChatResponse>(this.url, { question, history }).subscribe({
      next: res => {
        this.geminiOnline.set(res.source === 'GEMINI');
        this.messages.update(list => [...list, { role: 'assistant', text: res.answer, source: res.source }]);
        this.sending.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.messages.update(list => [...list, { role: 'assistant', text: this.errorText(err), error: true }]);
        this.sending.set(false);
      },
    });
  }

  private errorText(err: HttpErrorResponse): string {
    if (err.status === 0) return 'Serveur injoignable. Vérifiez que les services sont démarrés.';
    if (err.status === 401) return 'Votre session a expiré : reconnectez-vous.';
    if (err.status === 403) return 'Assistant réservé aux rôles ADMIN et MANAGER.';
    if (err.status === 504 || err.status === 503) return 'Le service d\'analyse ne répond pas pour le moment. Réessayez.';
    return err.error?.message || 'Une erreur est survenue. Réessayez.';
  }
}
